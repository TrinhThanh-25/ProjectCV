"""Validate prepared JSONL relationships without loading a database or uploading files."""

import argparse
import json
from collections import Counter
from decimal import Decimal
from pathlib import Path


def validate(root):
    errors = Counter()
    counts = {}

    def read(kind):
        records = list(rows_file(root / (kind + '.jsonl')))
        counts[kind] = len(records)
        ids = [r['id'] for r in records]
        errors['duplicate_' + kind + '_id'] += len(ids) - len(set(ids))
        return records

    def unique(values, name):
        values = list(values)
        errors[name] += len(values) - len(set(values))

    users = read('users')
    unique((r['username'] for r in users), 'duplicate_username')
    unique((r['email'] for r in users), 'duplicate_email')
    user_dates = {r['id']: r['joinedAt'] for r in users}
    del users
    role_users = set()
    for r in rows_file(root / 'user_roles.jsonl'):
        role_users.add(r['userId'])
        errors['role_reference'] += r['userId'] not in user_dates or r['roleName'] != 'USER'
    errors['missing_user_role'] += len(set(user_dates) - role_users)
    carts = read('carts')
    unique((r['userId'] for r in carts), 'duplicate_user_cart')
    errors['cart_user'] += sum(r['userId'] not in user_dates for r in carts)
    del carts
    categories = read('categories')
    category_ids = {r['id'] for r in categories}
    errors['category_parent'] += sum(r['parentId'] is not None and r['parentId'] not in category_ids for r in categories)
    shops = read('shops')
    unique((r['ownerId'] for r in shops), 'duplicate_shop_owner')
    owners = {r['id']: r['ownerId'] for r in shops}
    errors['shop_owner'] += sum(uid not in user_dates for uid in owners.values())
    products = read('products')
    product_shops = {r['id']: r['shopId'] for r in products}
    errors['product_fk'] += sum(r['shopId'] not in owners or r['categoryId'] not in category_ids for r in products)
    image_owners = {}
    final_keys = set()
    staging_keys = set()
    for r in read('image_uploads'):
        errors['duplicate_final_key'] += r['finalKey'] in final_keys
        errors['duplicate_staging_key'] += r['stagingKey'] in staging_keys
        final_keys.add(r['finalKey'])
        staging_keys.add(r['stagingKey'])
        owner = int(r['stagingKey'].split('/')[2])
        image_owners[r['id']] = owner
        errors['image_state_or_owner'] += r['status'] != 'COMPLETED' or owner not in user_dates
    def check_images(ids, owner):
        errors['image_fk_or_owner'] += sum(image_owners.get(i) != owner for i in ids)
    for r in products:
        check_images(r['imageIds'], owners[r['shopId']])
        errors['product_name_length'] += not 0 < len(r['productName']) <= 255
    del products
    file_ids = set()
    for r in rows_file(root / 'image_files.jsonl'):
        file_ids.add(r['imageUploadId'])
        errors['image_manifest_fk'] += r['imageUploadId'] not in image_owners
    errors['missing_image_manifest'] += len(set(image_owners) - file_ids)
    variants = read('variants')
    unique((r['sku'] for r in variants), 'duplicate_sku')
    unique(((r['productId'], r['optionCombination']) for r in variants), 'duplicate_options')
    variant_products = {r['id']: r['productId'] for r in variants}
    errors['variant_product'] += sum(pid not in product_shops for pid in variant_products.values())
    errors['product_without_variant'] += len(set(product_shops) - set(variant_products.values()))
    for r in variants:
        errors['variant_format'] += (len(r['sku']) > 255 or not r['sku'] or
                                    len(r['optionCombination'] or '') > 255 or Decimal(r['sellingPrice']) < 0)
        if r['imageId'] is not None:
            check_images([r['imageId']], owners[product_shops[r['productId']]])
    del variants
    inventory_variants = set()
    for r in read('inventories'):
        inventory_variants.add(r['productVariantId'])
        errors['inventory'] += r['productVariantId'] not in variant_products or not 0 <= r['reservedQuantity'] <= r['onHandQuantity']
    errors['missing_inventory'] += len(set(variant_products) - inventory_variants)
    checkouts = {r['id']: (r['userId'], Decimal(r['payableTotal'])) for r in read('checkouts')}
    orders = read('orders')
    unique((r['orderNumber'] for r in orders), 'duplicate_order_number')
    order_data = {}
    checkout_sums = Counter()
    for r in orders:
        checkout = checkouts[r['checkoutId']]
        amount = Decimal(r['payableTotal'])
        order_data[r['id']] = (checkout[0], r['shopId'], r['placedAt'], amount)
        checkout_sums[r['checkoutId']] += amount
        errors['order_total'] += amount != Decimal(r['merchandiseTotal']) - Decimal(r['discountTotal']) + Decimal(r['shippingFee'])
        errors['order_buyer_date'] += checkout[0] not in user_dates or user_dates[checkout[0]] > r['placedAt']
    del orders
    errors['checkout_total'] += sum(checkout_sums[cid] != value[1] for cid, value in checkouts.items())
    items = {}
    item_sums = Counter()
    for r in read('order_items'):
        order = order_data[r['orderId']]
        items[r['id']] = (r['orderId'], r['productVariantId'])
        amount = Decimal(r['lineTotal'])
        item_sums[r['orderId']] += amount
        errors['item_total'] += amount != Decimal(r['unitPriceSnapshot']) * r['quantity']
        errors['item_shop'] += product_shops[variant_products[r['productVariantId']]] != order[1]
        errors['snapshot_length'] += len(r['productNameSnapshot']) > 255 or len(r['variantOptionsSnapshot'] or '') > 255
    errors['order_item_total'] += sum(item_sums[oid] != value[3] for oid, value in order_data.items())
    for r in read('payments'):
        errors['payment_total'] += Decimal(r['amount']) != order_data[r['orderId']][3]
    reviewed_items = set()
    for r in read('reviews'):
        errors['duplicate_review_item'] += r['orderItemId'] in reviewed_items
        reviewed_items.add(r['orderItemId'])
        order = order_data[items[r['orderItemId']][0]]
        errors['review'] += r['userId'] != order[0] or not 1 <= r['rating'] <= 5 or r['createdAt'] < order[2] or len(r['imageIds']) > 10
        check_images(r['imageIds'], r['userId'])
    errors = {k: n for k, n in errors.items() if n}
    report = dict(valid=not errors, errors=errors, counts=counts)
    (root / 'validation-report.json').write_text(json.dumps(report, indent=2), encoding='utf-8')
    print(json.dumps(report, indent=2))
    if errors:
        raise SystemExit(1)


def rows_file(path):
    with path.open(encoding='utf-8') as stream:
        for line in stream:
            if line.strip():
                yield json.loads(line)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('dataset', type=Path)
    validate(parser.parse_args().dataset)
