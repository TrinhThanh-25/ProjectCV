"""Bounded wall-time measurements; no URLs, page data or credentials are stored."""
import inspect
import json
import math
import os
import time
from collections import Counter, deque
from contextlib import contextmanager
from functools import wraps
from uuid import uuid4

from collector.util.events import utc_now


class Timings:
    def __init__(self, root, *, enabled=False, interval_seconds=60, clock=time.perf_counter):
        self.root = root
        self.enabled = enabled
        self.interval = interval_seconds
        self.clock = clock
        self.run_id = uuid4().hex
        self.started_at = utc_now()
        self.started = self.last_flush = clock()
        self.active = False
        self.stages = {}
        self.counters = Counter()

    def start(self):
        if not self.active:
            self.started = self.last_flush = self.clock()
            self.started_at = utc_now()
            self.active = True

    @contextmanager
    def measure(self, stage, lane='foreground'):
        if not self.enabled:
            yield
            return
        start = self.clock()
        failed = False
        try:
            yield
        except BaseException:
            failed = True
            raise
        finally:
            elapsed = max(0, self.clock() - start)
            stats = self.stages.setdefault(stage, {
                'lane': lane, 'calls': 0, 'failed_calls': 0, 'total_seconds': 0.0,
                'max_seconds': 0.0, 'recent': deque(maxlen=512)
            })
            stats['calls'] += 1
            stats['failed_calls'] += int(failed)
            stats['total_seconds'] += elapsed
            stats['max_seconds'] = max(stats['max_seconds'], elapsed)
            stats['recent'].append(elapsed)

    def count(self, name, amount=1):
        if self.enabled:
            self.counters[name] += amount

    def snapshot(self):
        elapsed = max(0, self.clock() - self.started)
        stages = {}
        for name, stats in self.stages.items():
            recent = sorted(stats['recent'])
            stages[name] = {
                key: value for key, value in stats.items() if key != 'recent'
            }
            stages[name]['mean_seconds'] = stats['total_seconds'] / stats['calls']
            stages[name]['recent_p95_seconds'] = recent[math.ceil(len(recent) * 0.95) - 1]
        return {
            'run_id': self.run_id, 'started_at': self.started_at, 'updated_at': utc_now(),
            'elapsed_seconds': elapsed, 'counters': dict(self.counters), 'stages': stages,
            'products_per_minute': self.counters['products_inserted'] * 60 / elapsed if elapsed else 0,
            'measurement': 'wall time; total stages are nested; background image calls overlap each other and foreground waits; do not sum all stages',
            'percentile_sample': 'most recent 512 calls per stage; totals and means cover this run'
        }

    def flush(self, *, force=False):
        if not self.enabled or not self.active:
            return
        now = self.clock()
        if not force and now - self.last_flush < self.interval:
            return
        folder = self.root / 'metadata'
        folder.mkdir(parents=True, exist_ok=True)
        snapshot = self.snapshot()
        temporary = folder / 'timing-latest.tmp'
        temporary.write_text(json.dumps(snapshot, ensure_ascii=False, indent=2), encoding='utf-8')
        os.replace(temporary, folder / 'timing-latest.json')
        with (folder / 'timing-history.jsonl').open('a', encoding='utf-8') as stream:
            stream.write(json.dumps(snapshot, ensure_ascii=False) + '\n')
        self.last_flush = now


def timed(stage, lane='foreground'):
    """Observe an existing method without changing its return or exceptions."""
    def decorate(method):
        if inspect.iscoroutinefunction(method):
            @wraps(method)
            async def asynchronous(self, *args, **kwargs):
                with self.timings.measure(stage, lane):
                    return await method(self, *args, **kwargs)
            return asynchronous
        @wraps(method)
        def synchronous(self, *args, **kwargs):
            with self.timings.measure(stage, lane):
                return method(self, *args, **kwargs)
        return synchronous
    return decorate
