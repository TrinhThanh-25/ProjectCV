"""Resumable local-only PostgreSQL COPY and LocalStack S3 loader."""

import argparse
import concurrent.futures
import hashlib
import json
import os
import sqlite3
import time
from pathlib import Path
from urllib.parse import urlsplit

import boto3
import psycopg
from botocore.config import Config
from psycopg import sql

from validate_prepared_dataset import rows_file


TABLES = [
    ('users', 'users', 'id username email displayName password accountStatus joinedAt', {}),
    ('image_uploads', 'image_upload', 'id stagingKey finalKey contentType status createdAt expiresAt', {}),
    ('carts', 'carts', 'id userId', {'userId': 'users'}),
    ('shops', 'shops', 'id shopName ownerId address joinDate shopStatus', {'ownerId': 'users'}),
    ('categories', 'categories', 'id categoryName parentId', {'parentId': 'categories'}),
    ('products', 'products', 'id productName description productStatus shopId categoryId', {'shopId': 'shops', 'categoryId': 'categories'}),
    ('variants', 'product_variants', 'id productId sku optionCombination sellingPrice imageId', {'productId': 'products', 'imageId': 'image_uploads'}),
    ('inventories', 'inventories', 'id productVariantId onHandQuantity reservedQuantity', {'productVariantId': 'variants'}),
    ('checkouts', 'checkouts', 'id userId placedAt payableTotal checkoutStatus', {'userId': 'users'}),
    ('orders', 'orders', 'id checkoutId shopId orderNumber placedAt orderStatus merchandiseTotal discountTotal shippingFee payableTotal recipientNameSnapshot recipientPhoneSnapshot deliveryAddressSnapshot', {'checkoutId': 'checkouts', 'shopId': 'shops'}),
    ('order_items', 'order_items', 'id orderId productVariantId productNameSnapshot variantOptionsSnapshot imageIdSnapshot unitPriceSnapshot quantity lineTotal', {'orderId': 'orders', 'productVariantId': 'variants', 'imageIdSnapshot': 'image_uploads'}),
    ('payments', 'payments', 'id orderId paymentMethod paymentStatus amount paidAt', {'orderId': 'orders'}),
    ('reviews', 'reviews', 'id userId orderItemId rating comment createdAt', {'userId': 'users', 'orderItemId': 'order_items'}),
]


def environment(path):
    values = {}
    for line in path.read_text(encoding='utf-8-sig').splitlines():
        if '=' in line and not line.lstrip().startswith('#'):
            key, value = line.split('=', 1)
            values[key.strip()] = value.strip().strip('"').strip("'")
    return values | dict(os.environ)


def snake(name):
    return ''.join('_' + c.lower() if c.isupper() else c for c in name)


def dataset_fingerprint(dataset):
    digest = hashlib.sha256()
    for path in sorted(dataset.glob('*.jsonl')):
        digest.update(path.name.encode())
        with path.open('rb') as stream:
            for block in iter(lambda: stream.read(1024 * 1024), b''):
                digest.update(block)
    return digest.hexdigest()


def run(dataset, envfile, workers, *, cloud=None, docker_local=False, source_root=None, output_root=None,
        configure_bucket=True):
    env = cloud['env'] if cloud else environment(envfile)
    dburl = env.get('DB_URL', 'jdbc:postgresql://localhost:5432/projectcv')
    endpoint = env.get('S3_ENDPOINT', 'http://localhost:4566')
    allowed = {'localhost', '127.0.0.1', '::1'}
    if docker_local:
        # Only the dedicated local Compose service names; never arbitrary remote hosts.
        if cloud:
            raise ValueError('Docker-local mode cannot be combined with cloud mode')
        allowed |= {'postgres', 'localstack'}
    for value in [dburl.removeprefix('jdbc:')] + ([] if cloud else [endpoint]):
        if urlsplit(value).hostname not in allowed:
            raise ValueError('This loader only permits explicitly local endpoints')
    report = json.loads((dataset / 'validation-report.json').read_text())
    if not report['valid']:
        raise ValueError('Prepared data validation failed')
    print('Fingerprinting prepared JSONL files', flush=True)
    batch = dataset_fingerprint(dataset)
    prep = json.loads((dataset / 'preparation-report.json').read_text(encoding='utf8'))
    source = Path(source_root or (cloud['source'] if cloud else prep['sourceRoot']))
    output = Path(output_root or cloud['output']) if output_root or cloud else dataset
    output.mkdir(parents=True, exist_ok=True)
    print('Connecting to local PostgreSQL', flush=True)
    db = psycopg.connect(dburl.removeprefix('jdbc:'), user=env.get('DB_USERNAME', 'postgres'),
                         password=env.get('DB_PASSWORD', 'postgres'), autocommit=True,
                         **({} if docker_local else {'hostaddr': '127.0.0.1'}), connect_timeout=10)
    with db:
        locked = db.execute("SELECT pg_try_advisory_lock(hashtext('projectcv-offline-etl'))").fetchone()[0]
        if not locked:
            raise RuntimeError('Another import is running')
        db.execute('CREATE SCHEMA IF NOT EXISTS etl')
        db.execute('CREATE TABLE IF NOT EXISTS etl.id_map (batch TEXT, kind TEXT, source_id BIGINT, target_id BIGINT, PRIMARY KEY(batch,kind,source_id))')
        db.execute('CREATE TABLE IF NOT EXISTS etl.completed (batch TEXT, kind TEXT, row_count BIGINT, PRIMARY KEY(batch,kind))')
        maps = {}
        for kind, table, _, _ in TABLES:
            maps[kind] = dict(db.execute('SELECT source_id,target_id FROM etl.id_map WHERE batch=%s AND kind=%s', (batch, kind)))
            if not maps[kind]:
                ids = [r['id'] for r in rows_file(dataset / (kind + '.jsonl'))]
                targets = [r[0] for r in db.execute('SELECT nextval(pg_get_serial_sequence(%s, %s)) FROM generate_series(1,%s)', (table, 'id', len(ids)))]
                with db.transaction():
                    with db.cursor().copy('COPY etl.id_map (batch,kind,source_id,target_id) FROM STDIN') as copy:
                        for original, target in zip(ids, targets):
                            copy.write_row((batch, kind, original, target))
                maps[kind] = dict(zip(ids, targets))
            print('Mapped', kind, len(maps[kind]), flush=True)

        def image_keys(row):
            parts = row['finalKey'].split('/')
            owner = maps['users'][int(parts[2])]
            tail = parts[-1]
            return f'staging/users/{owner}/etl/{batch[:16]}/{tail}', f'images/etl/{batch[:16]}/users/{owner}/{tail}'

        bucket = env.get('S3_BUCKET', 'your-bucket-name')
        region = env.get('S3_REGION', 'ap-southeast-1')
        s3 = cloud['s3'] if cloud else boto3.client('s3', endpoint_url=endpoint, region_name=region,
                          aws_access_key_id=env.get('S3_ACCESS_KEY', 'localstack'),
                          aws_secret_access_key=env.get('S3_SECRET_KEY', 'localstack'),
                          config=Config(max_pool_connections=workers + 4, retries={'max_attempts': 5}, s3={'addressing_style': 'path'}))
        if cloud or not configure_bucket:
            s3.head_bucket(Bucket=bucket)
        else:
            existing = {b['Name'] for b in s3.list_buckets()['Buckets']}
            if bucket not in existing:
                creation = {} if region == 'us-east-1' else {'CreateBucketConfiguration': {'LocationConstraint': region}}
                s3.create_bucket(Bucket=bucket, **creation)
            if not docker_local:
                s3.put_bucket_cors(Bucket=bucket, CORSConfiguration={'CORSRules': [{'AllowedOrigins': ['http://localhost:5500', 'http://127.0.0.1:5500'], 'AllowedMethods': ['GET', 'HEAD', 'PUT'], 'AllowedHeaders': ['*'], 'ExposeHeaders': ['ETag'], 'MaxAgeSeconds': 3600}]})
        checkpoint = sqlite3.connect(output / 's3-import-checkpoint.sqlite')
        checkpoint.execute('CREATE TABLE IF NOT EXISTS uploaded (batch TEXT,bucket TEXT,endpoint TEXT,id INTEGER,size INTEGER,PRIMARY KEY(batch,bucket,endpoint,id))')
        # Check the remote inventory, not only a local checkpoint, before skipping an upload.
        remote = {}
        for page in s3.get_paginator('list_objects_v2').paginate(Bucket=bucket, Prefix=f'images/etl/{batch[:16]}/'):
            remote.update((o['Key'], o['Size']) for o in page.get('Contents', []))
        mime = {r['id']: r['contentType'] for r in rows_file(dataset / 'image_uploads.jsonl')}
        def upload(row):
            path = (source / row['sourcePath']).resolve()
            if not path.is_relative_to(source.resolve()):
                raise ValueError('Unsafe source image path')
            size = path.stat().st_size
            key = image_keys(row)[1]
            if remote.get(key) == size:
                meta = s3.head_object(Bucket=bucket, Key=key)
                if meta.get('Metadata', {}).get('sha256') == row['sha256']:
                    return row['imageUploadId'], size
            content = path.read_bytes()
            if hashlib.sha256(content).hexdigest() != row['sha256']:
                raise ValueError('Source image checksum mismatch: ' + row['sourcePath'])
            s3.put_object(Bucket=bucket, Key=key, Body=content, ContentType=mime[row['imageUploadId']],
                          ContentDisposition='inline', Metadata={'sha256': row['sha256']})
            return row['imageUploadId'], size
        count = 0
        with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
            pending = set()
            for row in rows_file(dataset / 'image_files.jsonl'):
                pending.add(pool.submit(upload, row))
                if len(pending) >= workers * 3:
                    done, pending = concurrent.futures.wait(pending, return_when=concurrent.futures.FIRST_COMPLETED)
                    for future in done:
                        iid, size = future.result()
                        checkpoint.execute('INSERT OR REPLACE INTO uploaded VALUES (?,?,?,?,?)', (batch, bucket, endpoint, iid, size))
                        count += 1
                    checkpoint.commit()
                    if count % 500 < len(done):
                        print('S3 images', count, '/', len(mime), flush=True)
            for future in concurrent.futures.as_completed(pending):
                iid, size = future.result()
                checkpoint.execute('INSERT OR REPLACE INTO uploaded VALUES (?,?,?,?,?)', (batch, bucket, endpoint, iid, size))
                count += 1
            checkpoint.commit()
        checkpoint.close()
        print('S3 complete', count, flush=True)

        completed = {r[0] for r in db.execute('SELECT kind FROM etl.completed WHERE batch=%s', (batch,))}
        def load(kind, table, fields, records):
            if kind in completed:
                print('Already committed', kind, flush=True)
                return
            total = 0
            with db.transaction():
                command = sql.SQL('COPY {} ({}) FROM STDIN').format(sql.Identifier(table), sql.SQL(',').join(map(sql.Identifier, fields)))
                with db.cursor().copy(command) as copy:
                    for record in records:
                        copy.write_row(record)
                        total += 1
                db.execute('INSERT INTO etl.completed VALUES (%s,%s,%s)', (batch, kind, total))
            print('Committed', kind, total, flush=True)
        for kind, table, fieldnames, fks in TABLES:
            fields = fieldnames.split()
            def records():
                for row in rows_file(dataset / (kind + '.jsonl')):
                    row['id'] = maps[kind][row['id']]
                    for name, target in fks.items():
                        if row.get(name) is not None:
                            row[name] = maps[target][row[name]]
                    if kind == 'image_uploads':
                        row['stagingKey'], row['finalKey'] = image_keys(row)
                    if kind == 'variants':
                        row['sku'] = 'DEMO-' + batch[:12] + '-' + str(row['id'])
                    if kind == 'orders':
                        row['orderNumber'] = 'DEMO-' + batch[:12] + '-' + str(row['id'])
                    yield tuple(row.get(name) for name in fields)
            load(kind, table, [snake(name) for name in fields], records())
        roles = dict(db.execute('SELECT role_name,id FROM roles'))
        load('user_roles', 'user_roles', ['user_id', 'role_id'], ((maps['users'][r['userId']], roles[r['roleName']]) for r in rows_file(dataset / 'user_roles.jsonl')))
        for kind, table, parent in [('products', 'product_images', 'product_id'), ('reviews', 'review_images', 'review_id')]:
            load(table, table, [parent, 'image_upload_id', 'display_order'],
                 ((maps[kind][r['id']], maps['image_uploads'][image], position)
                  for r in rows_file(dataset / (kind + '.jsonl')) for position, image in enumerate(r['imageIds'])))
        verification = {}
        for kind, table, _, _ in TABLES:
            db.execute(sql.SQL('ANALYZE {}').format(sql.Identifier(table)))
            actual = db.execute(sql.SQL('SELECT COUNT(*) FROM {} t JOIN etl.id_map m ON t.id=m.target_id WHERE m.batch=%s AND m.kind=%s').format(sql.Identifier(table)), (batch, kind)).fetchone()[0]
            if actual != len(maps[kind]):
                raise RuntimeError('Row count mismatch: ' + kind)
            verification[kind] = actual
        actual_images = sum(len(p.get('Contents', [])) for p in s3.get_paginator('list_objects_v2').paginate(Bucket=bucket, Prefix=f'images/etl/{batch[:16]}/'))
        if actual_images != len(mime):
            raise RuntimeError('S3 object count mismatch')
        result = dict(batch=batch, database=urlsplit(dburl.removeprefix('jdbc:')).path.lstrip('/'),
                      bucket=bucket, endpoint=endpoint, s3Objects=actual_images, rows=verification,
                      status='COMPLETE', completedAt=time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()))
        (output / 'import-report.json').write_text(json.dumps(result, indent=2), encoding='utf8')
        print(json.dumps(result, indent=2), flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--dataset', type=Path, required=True)
    parser.add_argument('--env-file', type=Path, required=True)
    parser.add_argument('--workers', type=int, default=12)
    args = parser.parse_args()
    run(args.dataset.resolve(), args.env_file, args.workers)
