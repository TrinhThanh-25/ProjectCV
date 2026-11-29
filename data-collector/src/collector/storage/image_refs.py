"""Resolve deferred image metadata without rewriting committed JSONL shards."""
import sqlite3
from contextlib import AbstractContextManager

from collector.models import ImageRecord


class ImageReferences(AbstractContextManager):
    def __init__(self, root):
        self.root = root
        path = root / 'indexes' / 'image_index.sqlite'
        self.db = sqlite3.connect(path.resolve().as_uri() + '?mode=ro', uri=True) if path.exists() else None
        if self.db:
            self.db.row_factory = sqlite3.Row

    def resolve(self, record):
        if not self.db:
            return record
        source = record.get('source', '').lower()
        for image in record.get('images', []) + [record[field] for field in ('avatar', 'banner') if record.get(field)]:
            if image.get('localPath'):
                continue
            row = self.db.execute('''SELECT i.*,u.collected_at FROM urls u JOIN images i ON i.sha256=u.sha256
                                     WHERE u.source=? AND u.url=?''', (source, image.get('sourceUrl'))).fetchone()
            if row and (self.root / row['local_path']).is_file():
                image.update(ImageRecord(source=source, sourceUrl=image['sourceUrl'], localPath=row['local_path'],
                    sha256=row['sha256'], contentType=row['content_type'], width=row['width'], height=row['height'],
                    fileSize=row['file_size'], collectedAt=row['collected_at']).model_dump())
        return record

    def __exit__(self, *args):
        if self.db:
            self.db.close()
