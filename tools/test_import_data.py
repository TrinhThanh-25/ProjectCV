"""Host import orchestration tests. No Docker, database or S3 connections."""
import io
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import MagicMock, patch

import import_data


class ImportDataTest(unittest.TestCase):
    def setUp(self):
        temporary_root = Path(__file__).resolve().parents[1] / 'target' / 'import-tool-tests'
        temporary_root.mkdir(parents=True, exist_ok=True)
        self.directory = tempfile.TemporaryDirectory(dir=temporary_root)
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.dataset = self.root / 'prepared'
        self.dataset.mkdir()
        (self.dataset / 'validation-report.json').write_text('{"valid":true}')
        self.source = self.root / 'source'
        (self.source / 'images').mkdir(parents=True)
        self.batch = 'a' * 64
        self.tracked = False
        self.nonempty_db = False
        self.db = MagicMock()
        self.db.__enter__.return_value = self.db
        self.db.execute.side_effect = self.query
        self.s3 = MagicMock()
        self.s3.list_objects_v2.return_value = {}
        self.s3.get_object.return_value = {'Body': io.BytesIO(json.dumps(
            {'batch': self.batch, 's3Objects': 1}).encode())}
        self.s3.get_paginator.return_value.paginate.return_value = [{'Contents': [{'Key': 'image'}]}]
        for patcher in [patch.object(import_data, 'ROOT', self.root),
                patch.object(import_data.sys, 'argv', ['import_data.py', '--dataset', str(self.dataset),
                    '--source', str(self.source)]), patch.dict(import_data.os.environ, {}, clear=True),
                patch.object(import_data, 'dataset_fingerprint', return_value=self.batch),
                patch.object(import_data.boto3, 'client', return_value=self.s3),
                patch.object(import_data.psycopg, 'connect', return_value=self.db)]:
            patcher.start()
            self.addCleanup(patcher.stop)
        self.runner = patch.object(import_data, 'run').start()
        self.addCleanup(patch.stopall)
        self.runner.side_effect = self.write_report

    def query(self, command, params=None):
        text = str(command)
        rows = [(0,)]
        if 'pg_try_advisory_lock' in text:
            rows = [(True,)]
        elif 'public.products' in text:
            rows = [('products',)]
        elif "to_regclass('etl.completed')" in text:
            rows = [('etl.completed' if self.tracked else None,)]
        elif text.startswith('SELECT EXISTS'):
            rows = [(self.nonempty_db,)]
        elif text.startswith('SELECT DISTINCT batch'):
            rows = [(self.batch,)]
        elif text.startswith('SELECT kind FROM'):
            kinds = {item[0] for item in import_data.TABLES} | {'user_roles', 'product_images', 'review_images'}
            rows = [(kind,) for kind in kinds]
        cursor = MagicMock()
        cursor.fetchone.return_value = rows[0]
        cursor.__iter__.return_value = iter(rows)
        return cursor

    def write_report(self, *args, **kwargs):
        output = kwargs['output_root']
        output.mkdir(parents=True)
        (output / 'import-report.json').write_text(json.dumps({'batch': self.batch, 's3Objects': 1}))

    def test_imports_when_database_and_bucket_are_empty(self):
        import_data.main()
        self.runner.assert_called_once()
        self.assertFalse(self.runner.call_args.kwargs['configure_bucket'])
        self.s3.put_object.assert_called_once()

    def test_refuses_untracked_nonempty_database(self):
        self.nonempty_db = True
        with self.assertRaisesRegex(RuntimeError, 'nonempty untracked database'):
            import_data.main()
        self.runner.assert_not_called()

    def test_refuses_untracked_nonempty_bucket(self):
        self.s3.list_objects_v2.return_value = {'Contents': [{'Key': 'existing'}]}
        with self.assertRaisesRegex(RuntimeError, 'nonempty untracked bucket'):
            import_data.main()
        self.runner.assert_not_called()

    def test_skips_when_database_and_bucket_have_complete_dataset(self):
        self.tracked = True
        import_data.main()
        self.runner.assert_not_called()
        self.s3.put_object.assert_not_called()


if __name__ == '__main__':
    unittest.main()
