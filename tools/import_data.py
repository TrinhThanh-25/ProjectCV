"""Import/resume the prepared crawler dataset into the local Compose services."""

import argparse
import json
import os
import sys
from pathlib import Path

import boto3
import psycopg
from botocore.config import Config
from botocore.exceptions import ClientError
from psycopg import sql

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'data-collector' / 'scripts'))
from import_prepared_dataset import TABLES, dataset_fingerprint, environment, run


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--dataset', type=Path)
    parser.add_argument('--source', type=Path)
    parser.add_argument('--workers', type=int)
    args = parser.parse_args()
    envfile = ROOT / '.env'
    env = environment(envfile) if envfile.exists() else dict(os.environ)
    dbport = int(env.get('DEV_POSTGRES_PORT', '15433'))
    s3port = int(env.get('DEV_S3_PORT', '4567'))
    endpoint = f'http://127.0.0.1:{s3port}'
    dburl = f'jdbc:postgresql://127.0.0.1:{dbport}/projectcv'
    # Match compose.dev.yml; ignore DB_URL/S3_ENDPOINT targeting older or remote services.
    os.environ.update(DB_URL=dburl, DB_USERNAME=env.get('DEV_POSTGRES_USER', 'postgres'),
        DB_PASSWORD=env.get('DEV_POSTGRES_PASSWORD', 'local-projectcv-only'), S3_ENDPOINT=endpoint,
        S3_BUCKET=env.get('DEV_S3_BUCKET', 'projectcv-images'),
        S3_REGION=env.get('DEV_S3_REGION', 'ap-southeast-1'), S3_ACCESS_KEY='test', S3_SECRET_KEY='test')
    dataset = (args.dataset or Path(env.get('DEV_PREPARED_DATASET_PATH',
        str(ROOT / 'data-collector/dataset/prepared-tiki-public')))).resolve()
    source = (args.source or Path(env.get('DEV_SOURCE_DATASET_PATH',
        str(ROOT / 'data-collector/dataset/tiki-public')))).resolve()
    output = ROOT / 'target' / 'local-import'
    if not (source / 'images').is_dir():
        raise RuntimeError('Source image directory is missing; pass --source')
    if not json.loads((dataset / 'validation-report.json').read_text())['valid']:
        raise RuntimeError('Prepared dataset has not passed validation')
    batch = dataset_fingerprint(dataset)
    bucket = os.environ['S3_BUCKET']
    region = os.environ['S3_REGION']
    s3 = boto3.client('s3', endpoint_url=endpoint, region_name=region,
        aws_access_key_id=os.environ['S3_ACCESS_KEY'], aws_secret_access_key=os.environ['S3_SECRET_KEY'],
        config=Config(signature_version='s3v4', s3={'addressing_style': 'path'}))
    try:
        s3.head_bucket(Bucket=bucket)
    except ClientError as error:
        if error.response['ResponseMetadata']['HTTPStatusCode'] != 404:
            raise
        creation = {} if region == 'us-east-1' else {'CreateBucketConfiguration': {'LocationConstraint': region}}
        s3.create_bucket(Bucket=bucket, **creation)
        print('Created local bucket', bucket, flush=True)
    s3.put_public_access_block(Bucket=bucket, PublicAccessBlockConfiguration=dict(
        BlockPublicAcls=True, IgnorePublicAcls=True, BlockPublicPolicy=True, RestrictPublicBuckets=True))
    origins = [origin.strip() for origin in env.get('DEV_FRONTEND_ORIGINS',
        'http://localhost:5500,http://127.0.0.1:5500').split(',') if origin.strip()]
    if not origins or any(not origin.startswith(('http://', 'https://')) for origin in origins):
        raise ValueError('Explicit browser origins are required')
    s3.put_bucket_cors(Bucket=bucket, CORSConfiguration={'CORSRules': [{
        'AllowedOrigins': origins, 'AllowedMethods': ['GET', 'HEAD', 'PUT'],
        'AllowedHeaders': ['*'], 'ExposeHeaders': ['ETag'], 'MaxAgeSeconds': 3600}]})
    marker = f'.bootstrap/{batch}.json'
    with psycopg.connect(dburl.removeprefix('jdbc:'), user=os.environ['DB_USERNAME'],
            password=os.environ['DB_PASSWORD'], autocommit=True) as db:
        if not db.execute("SELECT pg_try_advisory_lock(hashtext('projectcv-local-bootstrap'))").fetchone()[0]:
            raise RuntimeError('Another bootstrap is running')
        if db.execute("SELECT to_regclass('public.products')").fetchone()[0] is None:
            raise RuntimeError('Application schema is missing; start the backend and run Flyway first')
        tracked = db.execute("SELECT to_regclass('etl.completed')").fetchone()[0] is not None
        if not tracked and db.execute('SELECT EXISTS(SELECT 1 FROM products) OR EXISTS(SELECT 1 FROM users)').fetchone()[0]:
            raise RuntimeError('Refusing first import into a nonempty untracked database')
        if not tracked and s3.list_objects_v2(Bucket=bucket, MaxKeys=1).get('Contents'):
            raise RuntimeError('Refusing first import into a nonempty untracked bucket')
        complete = False
        if tracked:
            batches = {row[0] for row in db.execute('SELECT DISTINCT batch FROM etl.id_map')}
            if batches and batch not in batches:
                raise RuntimeError('A different dataset is already imported; use a separate Compose project/volume')
            expected = {kind for kind, _, _, _ in TABLES} | {'user_roles', 'product_images', 'review_images'}
            done = {row[0] for row in db.execute('SELECT kind FROM etl.completed WHERE batch=%s', (batch,))}
            if done == expected:
                # Detect deleted DB rows instead of trusting a marker file alone.
                for kind, table, _, _ in TABLES:
                    actual = db.execute(sql.SQL('SELECT COUNT(*) FROM {} t JOIN etl.id_map m '
                        'ON t.id=m.target_id WHERE m.batch=%s AND m.kind=%s').format(sql.Identifier(table)),
                        (batch, kind)).fetchone()[0]
                    recorded = db.execute('SELECT row_count FROM etl.completed WHERE batch=%s AND kind=%s',
                        (batch, kind)).fetchone()[0]
                    if actual != recorded:
                        raise RuntimeError('Imported database rows are missing; restore the DB volume: ' + kind)
                for table, column, kind in [('user_roles', 'user_id', 'users'),
                        ('product_images', 'product_id', 'products'), ('review_images', 'review_id', 'reviews')]:
                    actual = db.execute(sql.SQL('SELECT COUNT(*) FROM {} t JOIN etl.id_map m '
                        'ON t.{}=m.target_id WHERE m.batch=%s AND m.kind=%s').format(
                            sql.Identifier(table), sql.Identifier(column)), (batch, kind)).fetchone()[0]
                    recorded = db.execute('SELECT row_count FROM etl.completed WHERE batch=%s AND kind=%s',
                        (batch, table)).fetchone()[0]
                    if actual != recorded:
                        raise RuntimeError('Imported relationship rows changed; inspect DB before rerunning: ' + table)
                try:
                    stored = json.loads(s3.get_object(Bucket=bucket, Key=marker)['Body'].read())
                    objects = sum(len(page.get('Contents', [])) for page in s3.get_paginator('list_objects_v2')
                        .paginate(Bucket=bucket, Prefix=f'images/etl/{batch[:16]}/'))
                    complete = stored.get('batch') == batch and stored.get('s3Objects') == objects
                except ClientError as error:
                    if error.response['ResponseMetadata']['HTTPStatusCode'] != 404:
                        raise
        if complete:
            print('Dataset already complete in PostgreSQL and S3; skipping import', flush=True)
            return
        print('Importing/resuming; committed tables and matching S3 objects are not imported again', flush=True)
        workers = args.workers if args.workers is not None else int(env.get('DEV_IMPORT_WORKERS', '16'))
        if workers < 1:
            raise ValueError('Workers must be positive')
        run(dataset, Path(os.devnull), workers, source_root=source, output_root=output,
            configure_bucket=False)
        report = json.loads((output / 'import-report.json').read_text())
        s3.put_object(Bucket=bucket, Key=marker, Body=json.dumps(report).encode(), ContentType='application/json')
        print('Local database and image bootstrap completed', flush=True)


if __name__ == '__main__':
    main()
