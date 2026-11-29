"""Fictional user records whose display labels come from public reviews."""
import hashlib
import json
import unicodedata

from collector.sources.tiki.privacy import catalog_text
from collector.util.events import utc_now


class ReviewUsers:
    def __init__(self, store, budget):
        self.store, self.budget = store, budget
        self.db, self.root = store.state.db, store.root

    def ensure(self, source, record):
        return self.ensure_many(source, [record])[0]

    def ensure_many(self, source, records):
        pending, known, result = [], {}, []
        next_id = None
        for record in records:
            label = catalog_text(record.get('reviewerDisplayName'))
            # Preserve the existing alias policy, including distinct masked names.
            alias = label if label and '*' not in label else record['sourceId']
            key = hashlib.sha256(f"{source}:{unicodedata.normalize('NFC', alias)}".encode()).hexdigest()
            if key not in known:
                existing = self.db.execute('SELECT id FROM review_users WHERE user_key=?', (key,)).fetchone()
                if existing:
                    known[key] = existing[0]
                else:
                    if next_id is None:
                        next_id = self.db.execute('SELECT COALESCE(MAX(id),0)+1 FROM review_users').fetchone()[0]
                    user_id = next_id
                    next_id += 1
                    known[key] = user_id
                    value = {"id": user_id, "dataOrigin": "SYNTHETIC", "displayNameOrigin": "PUBLIC_REVIEW_LABEL" if label else "SYNTHETIC",
                             "isRealAccount": False, "displayName": label or f"Demo Reviewer {user_id}",
                             "username": f"tiki_review_{user_id:09d}", "email": f"tiki_review_{user_id:09d}@example.invalid",
                             "password": "!synthetic-disabled", "profileImageUrl": None, "phoneNumber": None,
                             "accountStatus": "ACTIVE", "collectedAt": utc_now()}
                    data = (json.dumps(value, ensure_ascii=False) + '\n').encode('utf-8')
                    relative = f"synthetic/review_users/users_{(user_id-1)//self.store.limit+1:06d}.jsonl"
                    pending.append((key, user_id, relative, data))
            result.append(known[key])
        if not pending:
            return result
        written = sum(len(data) for _, _, _, data in pending)
        self.budget.check(written)
        try:
            with self.db:
                with self.store.durable_writes() as write:
                    for key, user_id, relative, data in pending:
                        path = self.root / relative
                        path.parent.mkdir(parents=True, exist_ok=True)
                        offset = write(path, data)
                        self.db.execute("INSERT INTO shards VALUES(?,?,1) ON CONFLICT(path) DO UPDATE SET size=excluded.size,count=shards.count+1", (relative, offset + len(data)))
                        self.db.execute("INSERT INTO review_users VALUES(?,?,?,?,?)", (key, user_id, relative, offset, len(data)))
        except BaseException:
            self.store.recover()
            raise
        self.budget.account(written)
        return result
