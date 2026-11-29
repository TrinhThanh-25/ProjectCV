"""Prepare a separate demo dataset. Never connects to PostgreSQL or S3."""

import argparse
import json
import os
import sqlite3
from collections import Counter
from contextlib import ExitStack
from datetime import datetime, timedelta, timezone
from decimal import Decimal
from pathlib import Path, PurePosixPath


def rows(directory):
    for path in sorted(directory.glob('*.jsonl')):
        with path.open(encoding='utf-8') as stream:
            for line in stream:
                if line.strip():
                    yield json.loads(line)


def prepare(source, output):
    source = source.resolve()
    output = output.resolve()
    if output == source or output.is_relative_to(source):
        raise ValueError('Output must be outside the source dataset')
    inputs = sorted((source / 'real/tiki/normalized').rglob('*.jsonl'))
    inputs += sorted((source / 'synthetic/review_users').glob('*.jsonl'))
    snapshots = {str(p): (p.stat().st_size, p.stat().st_mtime_ns) for p in inputs}
    normalized = source / 'real/tiki/normalized'
    categories = {r['sourceId']: r for r in rows(normalized / 'categories')}
    shops = {r['sourceId']: r for r in rows(normalized / 'shops')}
    category_ids = {key: i for i, key in enumerate(categories, 1)}
    shop_ids = {key: i for i, key in enumerate(shops, 1)}
    users = {r['id']: r for r in rows(source / 'synthetic/review_users')}
    products = {}
    excluded = []
    for record in rows(normalized / 'products'):
        if (record.get('sourceShopId') not in shops
                or (record.get('category') or {}).get('sourceCategoryId') not in categories):
            excluded.append(record['sourceId'])
        else:
            products[record['sourceId']] = record
    product_ids = {key: i for i, key in enumerate(products, 1)}
    joined = {}
    for review in rows(normalized / 'reviews'):
        if review['sourceProductId'] in products:
            date = datetime.fromisoformat(review['createdAt']).astimezone(timezone.utc)
            uid = review['syntheticUserId']
            joined[uid] = min(joined.get(uid, date), date)
    output.mkdir(parents=True, exist_ok=False)
    counts = Counter()
    with ExitStack() as stack:
        streams = {}

        def emit(kind, record):
            if kind not in streams:
                streams[kind] = stack.enter_context((output / (kind + '.jsonl')).open('w', encoding='utf-8'))
            streams[kind].write(json.dumps(record, ensure_ascii=False, separators=(',', ':')) + '\n')
            counts[kind] += 1

        def stamp(date):
            return date.astimezone(timezone.utc).isoformat()

        def money(value):
            number = Decimal(str(value))
            if not number.is_finite() or number < 0 or number != number.quantize(Decimal('.01')):
                raise ValueError('Invalid money: ' + str(value))
            return format(number, '.2f')

        conn = stack.enter_context(sqlite3.connect((source / 'indexes/image_index.sqlite').as_uri() + '?mode=ro', uri=True))
        binaries = {sha: (path, mime) for sha, path, mime in conn.execute('SELECT sha256,local_path,content_type FROM images')}
        urls = dict(conn.execute('SELECT url,sha256 FROM urls'))
        available_files = {
            (Path(directory) / name).relative_to(source).as_posix()
            for directory, _, names in os.walk(source / 'images') for name in names
        }
        uploads = {}
        # One upload per owner/content; repeated positions still refer to the same ID.
        def images(references, owner):
            result = []
            for reference in references or []:
                sha = reference.get('sha256') or urls.get(reference.get('sourceUrl'))
                if sha not in binaries:
                    counts['dropped_image_occurrences'] += 1
                    continue
                key = (owner, sha)
                if key not in uploads:
                    path, mime = binaries[sha]
                    relative = PurePosixPath(path)
                    if relative.is_absolute() or '..' in relative.parts or path not in available_files:
                        raise ValueError('Missing or unsafe image: ' + path)
                    iid = len(uploads) + 1
                    uploads[key] = iid
                    suffix = Path(path).suffix
                    emit('image_uploads', dict(id=iid, stagingKey=f'staging/users/{owner}/import/{sha}',
                         finalKey=f'images/users/{owner}/{sha}{suffix}', contentType=mime,
                         status='COMPLETED', createdAt='2026-10-01T00:00:00Z',
                         expiresAt='2026-10-01T01:00:00Z'))
                    emit('image_files', dict(imageUploadId=iid, sourcePath=path, sha256=sha,
                         finalKey=f'images/users/{owner}/{sha}{suffix}'))
                result.append(uploads[key])
            return result

        for uid, record in users.items():
            date = joined.get(uid, datetime(2026, 10, 1, tzinfo=timezone.utc)) - timedelta(days=30)
            emit('users', dict(id=uid, username=record['username'], email=record['email'],
                 displayName=record['displayName'], password=None, accountStatus='ACTIVE',
                 joinedAt=stamp(date), dataOrigin='SYNTHETIC', displayNameOrigin='PUBLIC_REVIEW_LABEL'))
            emit('user_roles', dict(userId=uid, roleName='USER'))
            emit('carts', dict(id=uid, userId=uid))
        owner_base = max(users)
        for source_id, record in shops.items():
            sid = shop_ids[source_id]
            owner = owner_base + sid
            emit('users', dict(id=owner, username=f'demo_shop_owner_{sid:06d}',
                 email=f'demo_shop_owner_{sid:06d}@example.invalid', displayName=f'Demo Shop Owner {sid}',
                 password=None, accountStatus='ACTIVE', joinedAt='2010-01-01T00:00:00', dataOrigin='SYNTHETIC'))
            emit('user_roles', dict(userId=owner, roleName='USER'))
            emit('carts', dict(id=owner, userId=owner))
            emit('shops', dict(id=sid, source='TIKI', sourceId=source_id, shopName=record['name'],
                 ownerId=owner, address=f'DEMO ADDRESS {sid}, Synthetic District, Test City',
                 joinDate='2010-01-01T00:00:00', shopStatus='ACTIVE',
                 syntheticFields=['ownerId', 'address', 'joinDate', 'shopStatus']))
        for source_id, record in categories.items():
            parent = record.get('parentSourceCategoryId')
            if parent and parent not in category_ids:
                raise ValueError('Unknown category parent: ' + parent)
            emit('categories', dict(id=category_ids[source_id], source='TIKI', sourceId=source_id,
                 categoryName=record['name'], parentId=category_ids.get(parent)))
        for source_id, record in products.items():
            owner = owner_base + shop_ids[record['sourceShopId']]
            emit('products', dict(id=product_ids[source_id], source='TIKI', sourceId=source_id,
                 productName=record['name'], description=record.get('description'),
                 productStatus='ACTIVE', shopId=shop_ids[record['sourceShopId']],
                 categoryId=category_ids[record['category']['sourceCategoryId']],
                 imageIds=images(record.get('images'), owner), syntheticFields=['productStatus']))
        for source_id in excluded:
            emit('excluded_products', dict(sourceId=source_id, reason='missing_shop_or_category'))
        variants = {}
        combinations = set()

        def variant(record, default=False):
            source_product = record['sourceProductId']
            product = products[source_product]
            options = None if default else json.dumps(record.get('options') or {}, ensure_ascii=False, sort_keys=True, separators=(',', ':'))
            if options and len(options) > 255:
                raise ValueError('Options exceed column length')
            key = (source_product, options)
            if key in combinations:
                emit('excluded_variants', dict(sourceId=record['sourceId'], reason='duplicate_options'))
                return
            combinations.add(key)
            vid = counts['variants'] + 1
            owner = owner_base + shop_ids[product['sourceShopId']]
            pictures = images(record.get('images'), owner)
            row = dict(id=vid, source='TIKI', sourceId=record['sourceId'],
                       productId=product_ids[source_product], sku=f'DEMO-TIKI-{vid:08d}',
                       optionCombination=options, sellingPrice=money(record['price']),
                       imageId=pictures[0] if pictures else None, dataOrigin='SYNTHETIC' if default else 'REAL',
                       syntheticFields=['sku'] + (['defaultVariant'] if default else []))
            emit('variants', row)
            emit('inventories', dict(id=vid, productVariantId=vid, onHandQuantity=1000,
                 reservedQuantity=0, dataOrigin='SYNTHETIC'))
            variants.setdefault(source_product, row)
            if default:
                counts['default_variants'] += 1

        for record in rows(normalized / 'variants'):
            if record['sourceProductId'] in products:
                variant(record)
            else:
                emit('excluded_variants', dict(sourceId=record['sourceId'], reason='excluded_parent_product'))
        for source_id, product in products.items():
            if source_id not in variants:
                variant(dict(sourceId='default:' + source_id, sourceProductId=source_id,
                             price=product['price'], images=product.get('images')), default=True)
        for review in rows(normalized / 'reviews'):
            source_product = review['sourceProductId']
            if source_product not in products:
                emit('excluded_reviews', dict(sourceId=review['sourceId'], reason='excluded_parent_product'))
                continue
            uid = review['syntheticUserId']
            if uid not in users or not 1 <= review['rating'] <= 5:
                raise ValueError('Invalid review user/rating')
            rid = counts['reviews'] + 1
            product = products[source_product]
            chosen = variants[source_product]
            date = datetime.fromisoformat(review['createdAt']).astimezone(timezone.utc)
            placed = stamp(date - timedelta(days=7))
            amount = chosen['sellingPrice']
            emit('checkouts', dict(id=rid, userId=uid, placedAt=placed, payableTotal=amount,
                 checkoutStatus='COMPLETED', dataOrigin='SYNTHETIC'))
            emit('orders', dict(id=rid, checkoutId=rid, shopId=shop_ids[product['sourceShopId']],
                 orderNumber=f'DEMO-CRAWL-{rid:09d}', placedAt=placed, orderStatus='COMPLETED',
                 merchandiseTotal=amount, discountTotal='0.00', shippingFee='0.00', payableTotal=amount,
                 recipientNameSnapshot=f'Demo Recipient {uid}', recipientPhoneSnapshot='0000000000',
                 deliveryAddressSnapshot=f'DEMO ADDRESS {uid}, Synthetic District, Test City', dataOrigin='SYNTHETIC'))
            emit('order_items', dict(id=rid, orderId=rid, productVariantId=chosen['id'],
                 productNameSnapshot=product['name'], variantOptionsSnapshot=chosen['optionCombination'],
                 imageIdSnapshot=chosen['imageId'], unitPriceSnapshot=amount, quantity=1,
                 lineTotal=amount, dataOrigin='SYNTHETIC'))
            emit('payments', dict(id=rid, orderId=rid, paymentMethod='COD', paymentStatus='SUCCESS',
                 amount=amount, paidAt=stamp(date - timedelta(days=1)), dataOrigin='SYNTHETIC'))
            pictures = images(review.get('images'), uid)
            if len(pictures) > 10:
                raise ValueError('Review exceeds ten image occurrences')
            emit('reviews', dict(id=rid, source='TIKI', sourceId=review['sourceId'], userId=uid,
                 orderItemId=rid, rating=review['rating'], comment=review.get('comment'),
                 createdAt=stamp(date), imageIds=pictures, dataOrigin='REAL',
                 syntheticFields=['userId', 'orderItemId']))
        if snapshots != {str(p): (p.stat().st_size, p.stat().st_mtime_ns) for p in inputs}:
            raise RuntimeError('Crawler files changed during preparation; discard this output')
        summary = dict(sourceRoot=str(source), counts=dict(counts),
                       idPolicy='Prepared IDs are local to this dataset; ETL must map to database IDs.',
                       timezonePolicy='Absolute timestamps include an explicit UTC offset.',
                       imagePolicy='Files remain in sourceRoot; repeat image IDs preserve occurrences.',
                       authorityPolicy='Resolve roleName using V4 seed; no fixed role IDs.',
                       passwordPolicy='NULL passwords disable local login for synthetic accounts.',
                       validation='Source links, option uniqueness, money, image files and source stability checked; independent validation still required.')
        (output / 'preparation-report.json').write_text(json.dumps(summary, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps(summary, ensure_ascii=True, indent=2))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    prepare(args.source, args.output)
