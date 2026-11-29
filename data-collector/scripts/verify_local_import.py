"""Read-only relational and S3 round-trip checks after a completed local import."""

import argparse
import hashlib
import json
from pathlib import Path
from urllib.request import urlopen

import boto3
import psycopg
from botocore.config import Config

from import_prepared_dataset import environment


def verify(dataset, envfile, *, cloud=None, docker_local=False):
    env = cloud['env'] if cloud else environment(envfile)
    report = json.loads((dataset / 'import-report.json').read_text())
    if docker_local:
        expected_endpoint = 'http://localstack:' + env.get('DEV_S3_PORT', '4567')
        if (cloud or env.get('BOOTSTRAP_LOCAL_ONLY') != 'true'
                or env['DB_URL'] != 'jdbc:postgresql://postgres:5432/projectcv'
                or report['endpoint'] != expected_endpoint
                or report['bucket'] != env['S3_BUCKET'] or report.get('status') != 'COMPLETE'):
            raise ValueError('Only a completed dedicated local Compose import can be verified')
    if not cloud and not docker_local and report['endpoint'] not in ('http://localhost:4566', 'http://127.0.0.1:4566'):
        raise ValueError('Only local S3 verification is permitted')
    if not cloud and not docker_local and 'localhost:15432/projectcv' not in env['DB_URL'] and '127.0.0.1:15432/projectcv' not in env['DB_URL']:
        raise ValueError('Only the local import database is permitted')
    results = {}
    with psycopg.connect(env['DB_URL'].removeprefix('jdbc:'), user=env['DB_USERNAME'],
                         password=env['DB_PASSWORD'], **({} if docker_local else {'hostaddr': '127.0.0.1'}), connect_timeout=10) as db:
        db.execute('SET TRANSACTION READ ONLY')
        db.execute('SET LOCAL max_parallel_workers_per_gather = 0')
        checks = {
            'review_buyer_mismatch': 'SELECT COUNT(*) FROM reviews r JOIN order_items i ON i.id=r.order_item_id JOIN orders o ON o.id=i.order_id JOIN checkouts c ON c.id=o.checkout_id WHERE r.user_id<>c.user_id',
            'item_shop_mismatch': 'SELECT COUNT(*) FROM order_items i JOIN orders o ON o.id=i.order_id JOIN product_variants v ON v.id=i.product_variant_id JOIN products p ON p.id=v.product_id WHERE p.shop_id<>o.shop_id',
            'item_amount_mismatch': 'SELECT COUNT(*) FROM order_items WHERE line_total<>unit_price_snapshot*quantity',
            'payment_amount_mismatch': 'SELECT COUNT(*) FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.amount<>o.payable_total',
            'order_amount_mismatch': 'SELECT COUNT(*) FROM orders WHERE payable_total<>merchandise_total-discount_total+shipping_fee',
            'checkout_amount_mismatch': 'SELECT COUNT(*) FROM checkouts c LEFT JOIN (SELECT checkout_id,SUM(payable_total) AS total FROM orders GROUP BY checkout_id) o ON o.checkout_id=c.id WHERE c.payable_total<>COALESCE(o.total,0)',
            'invalid_inventory': 'SELECT COUNT(*) FROM inventories WHERE reserved_quantity<0 OR reserved_quantity>on_hand_quantity',
            'product_without_variant': 'SELECT COUNT(*) FROM products p WHERE NOT EXISTS(SELECT 1 FROM product_variants v WHERE v.product_id=p.id)',
        }
        for name, query in checks.items():
            results[name] = db.execute(query).fetchone()[0]
        results['max_description_length'] = db.execute('SELECT MAX(LENGTH(description)) FROM products').fetchone()[0]
        results['max_comment_length'] = db.execute('SELECT MAX(LENGTH(comment)) FROM reviews').fetchone()[0]
        results['products_with_repeated_images'] = db.execute('SELECT COUNT(*) FROM (SELECT product_id FROM product_images GROUP BY product_id HAVING COUNT(*)>COUNT(DISTINCT image_upload_id)) x').fetchone()[0]
        results['reviews_with_repeated_images'] = db.execute('SELECT COUNT(*) FROM (SELECT review_id FROM review_images GROUP BY review_id HAVING COUNT(*)>COUNT(DISTINCT image_upload_id)) x').fetchone()[0]
        samples = db.execute("SELECT u.final_key,u.content_type FROM image_upload u JOIN etl.id_map m ON m.target_id=u.id AND m.kind='image_uploads' WHERE m.batch=%s ORDER BY m.source_id LIMIT 5", (report['batch'],)).fetchall()
    s3 = cloud['s3'] if cloud else boto3.client('s3', endpoint_url=report['endpoint'], region_name=env.get('S3_REGION', 'ap-southeast-1'),
                      aws_access_key_id=env.get('S3_ACCESS_KEY', 'localstack'), aws_secret_access_key=env.get('S3_SECRET_KEY', 'localstack'),
                      config=Config(signature_version='s3v4', s3={'addressing_style': 'path'}))
    round_trips = 0
    for key, mime in samples:
        response = s3.get_object(Bucket=report['bucket'], Key=key)
        with response['Body'] as body:
            digest = hashlib.sha256(body.read()).hexdigest()
        if digest != response['Metadata']['sha256'] or response['ContentType'] != mime:
            raise ValueError('S3 round-trip checksum/MIME mismatch')
        url = s3.generate_presigned_url('get_object', Params={'Bucket': report['bucket'], 'Key': key}, ExpiresIn=60)
        with urlopen(url, timeout=20) as downloaded:
            if hashlib.sha256(downloaded.read()).hexdigest() != digest:
                raise ValueError('Presigned GET checksum mismatch')
        round_trips += 1
    if any(results[name] for name in checks):
        raise ValueError('Relational integrity checks failed: ' + str(results))
    output = dict(valid=True, relational=results, s3_downloads_verified=round_trips)
    (dataset / 'post-import-verification.json').write_text(json.dumps(output, indent=2), encoding='utf8')
    print(json.dumps(output, indent=2))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--dataset', type=Path, required=True)
    parser.add_argument('--env-file', type=Path, required=True)
    parser.add_argument('--docker-local', action='store_true', help='Verify only the dedicated local Compose services')
    args = parser.parse_args()
    verify(args.dataset, args.env_file, docker_local=args.docker_local)
