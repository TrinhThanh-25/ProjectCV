"""Read-only quality samples and timing comparisons before/after optimization."""
import argparse
import json
import sqlite3
import time
from pathlib import Path

from collector.storage.image_refs import ImageReferences


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('phase', choices=['before', 'after'])
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1] / 'dataset/tiki-public'
    metadata = root / 'metadata'
    baseline = metadata / 'optimization-before.json'
    with sqlite3.connect((root / 'indexes/crawl_state.sqlite').as_uri() + '?mode=ro', uri=True) as db:
        if args.phase == 'before':
            rows = db.execute("SELECT rowid,path,offset,length FROM records WHERE kind='products' ORDER BY rowid DESC LIMIT 150").fetchall()
        else:
            marker = json.loads(baseline.read_text())['baseline_product_rowid']
            rows = db.execute("SELECT rowid,path,offset,length FROM records WHERE kind='products' AND rowid>? ORDER BY rowid", (marker,)).fetchall()
        records = []
        with ImageReferences(root) as images:
            for _, path, offset, length in rows:
                with (root / path).open('rb') as stream:
                    stream.seek(offset)
                    records.append(images.resolve(json.loads(stream.read(length))))
        timing = json.loads((metadata / 'timing-latest.json').read_text())
        stages = timing['stages']
        group_names = {
            'request_pacing': ['request_pacing'], 'obstacle_check': ['obstacle_check'],
            'browser_goto': ['browser_goto'],
            'parsing': ['readiness_parse', 'discovery_parse', 'catalog_parse', 'review_parse', 'shop_parse'],
            'html_capture': ['html_capture'], 'record_write': ['record_write'],
            'validation': ['optimization_obstacle_validation', 'optimization_parse_validation']
        }
        groups = {name: sum(stages.get(stage, {}).get('total_seconds', 0) for stage in names)
                  for name, names in group_names.items()}
        result = {
            'captured_at': time.time(), 'sample_size': len(records),
            'missing_fields': {field: sum(r.get(field) in (None, '', []) for r in records)
                for field in ['name', 'price', 'description', 'images', 'category', 'sourceShopId', 'rating', 'reviewCount', 'soldCount']},
            'image_urls': sum(len(r.get('images', [])) for r in records),
            'downloaded_images': sum(bool(image.get('localPath')) for r in records for image in r.get('images', [])),
            'source_state': db.execute('SELECT status,reason FROM source_state').fetchall(),
            'total_counts': db.execute('SELECT kind,COUNT(*) FROM records GROUP BY kind').fetchall(),
            'crawl_integrity': db.execute('PRAGMA quick_check').fetchone()[0],
            'timing': timing, 'stage_groups_seconds': groups
        }
        if args.phase == 'before':
            result['baseline_product_rowid'] = max(row[0] for row in rows)
        if records:
            ids = [r['sourceId'] for r in records]
            placeholders = ','.join('?' for _ in ids)
            result['review_checkpoints'] = db.execute(f'SELECT status,coverage,reason,COUNT(*) FROM review_jobs WHERE product_id IN ({placeholders}) GROUP BY status,coverage,reason', ids).fetchall()
    with sqlite3.connect((root / 'indexes/image_index.sqlite').as_uri() + '?mode=ro', uri=True) as db:
        result['image_queue'] = db.execute('SELECT status,COUNT(*) FROM download_queue GROUP BY status').fetchall()
        result['image_integrity'] = db.execute('PRAGMA quick_check').fetchone()[0]
    (metadata / f'optimization-{args.phase}.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
    summary = {key: value for key, value in result.items() if key != 'timing'}
    summary['timing_summary'] = {'elapsed_seconds': timing['elapsed_seconds'], 'products_per_minute': timing['products_per_minute'], 'counters': timing['counters']}
    print(json.dumps(summary, ensure_ascii=False))


if __name__ == '__main__':
    main()
