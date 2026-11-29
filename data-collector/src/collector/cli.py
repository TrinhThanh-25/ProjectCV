import argparse
import asyncio
import json
from pathlib import Path

from collector.browser.chrome import detect_profiles
from collector.config import load_settings
from collector.reports import audit_tiki_privacy, report, validate
from collector.schema import write_schema
from collector.storage.lock import DatasetLock
from collector.util.errors import CollectorPaused


def positive_int(value):
    result = int(value)
    if result <= 0:
        raise argparse.ArgumentTypeError("Must be a positive integer")
    return result


def parser():
    root = Path(__file__).resolve().parents[2]
    cli = argparse.ArgumentParser(description="Phase 1: real-first public e-commerce collection using installed Chrome")
    cli.add_argument("--config", type=Path, default=root / "config/settings.yaml")
    commands = cli.add_subparsers(dest="command", required=True)
    crawl = commands.add_parser("crawl")
    crawl.add_argument("source", choices=["all", "shopee", "lazada", "tiki"])
    crawl.add_argument("--limit-products", type=positive_int)
    crawl.add_argument("--max-pages", type=positive_int)
    crawl.add_argument("--seed-url", action="append", default=[])
    crawl.add_argument("--real-first", action="store_true", default=True)
    crawl.add_argument("--dry-run", action="store_true", help="collect at most 100 new real products; no synthetic data")
    crawl.add_argument("--retry-failed", action="store_true", help="retry failed parsers after fixing selectors")
    crawl.add_argument("--retry-partial-reviews", action="store_true", help="revisit only partial/unavailable review jobs after updating public pagination/parser")
    crawl.add_argument("--manual-wait-seconds", type=positive_int, help="override the manual login/verification timeout")
    profiles = commands.add_parser("profiles")
    profiles.add_argument("--user-data-dir", type=Path)
    commands.add_parser("stats")
    commands.add_parser("coverage")
    validation = commands.add_parser("validate")
    validation.add_argument("--skip-hashes", action="store_true", help="faster check, explicitly skip image hash verification")
    commands.add_parser("privacy-audit", help="audit raw and normalized Tiki catalog exports for excluded personal data")
    for name in ("generate-private", "benchmark-stats", "benchmark-validate", "performance-run"):
        command = commands.add_parser(name)
        command.add_argument("--benchmark-config", type=Path, default=root / "config/performance.yaml")
        if name == "benchmark-validate":
            command.add_argument("--quick", action="store_true", help="skip streaming monetary and timestamp checks")
        if name == "generate-private":
            command.add_argument("--refresh-catalog", action="store_true", help="add new real catalog records without changing existing benchmark IDs")
        if name == "performance-run":
            command.add_argument("--follow-catalog", action="store_true", help="after private generation, absorb catalog collected by the running crawler")
    schema = commands.add_parser("inspect-backend")
    schema.add_argument("--project-root", type=Path, default=root.parent)
    schema.add_argument("--output", type=Path, default=root / "docs/backend-schema.json")
    commands.add_parser("synthetic-plan", help="report shortages and why catalog synthesis is still locked")
    return cli


async def run_crawl(settings, args, selector_dir):
    from collector.runner import Runner
    runner = Runner(settings, selector_dir)
    try:
        names = settings.crawl.source_priority if args.source == "all" else [args.source]
        if args.seed_url and args.source == "all":
            raise ValueError("Use --seed-url with an individual source")
        limit = args.limit_products or (100 if args.dry_run else None)
        await runner.crawl(names, limit, args.seed_url, args.max_pages, args.retry_failed, args.retry_partial_reviews)
    finally:
        await runner.close()


def main():
    args = parser().parse_args()
    if args.command in {"generate-private", "benchmark-stats", "benchmark-validate", "performance-run"}:
        from collector.benchmark.config import load_benchmark_settings
        from collector.benchmark.generator import generate_private
        from collector.benchmark.reports import benchmark_report, validate_benchmark
        settings = load_benchmark_settings(args.benchmark_config)
        try:
            if args.command == "generate-private":
                generate_private(settings, refresh_catalog=args.refresh_catalog)
                result = benchmark_report(settings)
            elif args.command == "performance-run":
                from collector.benchmark.pipeline import performance_run
                result = performance_run(settings, follow_catalog=args.follow_catalog)
            elif args.command == "benchmark-validate":
                with DatasetLock(settings.output_dir):
                    result = validate_benchmark(settings, deep=not args.quick)
                if not result["valid"]:
                    print(json.dumps(result, indent=2, ensure_ascii=False))
                    raise SystemExit(1)
            else:
                result = benchmark_report(settings)
            print(json.dumps(result, indent=2, ensure_ascii=False))
        except CollectorPaused as exc:
            print(str(exc), flush=True)
            raise SystemExit(2) from None
        except KeyboardInterrupt:
            print("BENCHMARK_STOPPED: resume the same command; committed batches are preserved", flush=True)
            raise SystemExit(130) from None
        return
    if args.command == "profiles":
        print(json.dumps({"profiles": detect_profiles(args.user_data_dir), "note": "Only directory/name metadata; default Chrome user data cannot be automated on Chrome >=136. Configure a dedicated profile."}, indent=2, ensure_ascii=False))
        return
    if args.command == "inspect-backend":
        write_schema(args.project_root.resolve(), args.output.resolve())
        print(f"Schema snapshot written to {args.output}")
        return
    settings = load_settings(args.config)
    if args.command == "crawl" and args.manual_wait_seconds:
        settings.browser.manual_action_timeout_seconds = args.manual_wait_seconds
    root = settings.storage.dataset_dir
    with DatasetLock(root):
        try:
            if args.command == "crawl":
                asyncio.run(run_crawl(settings, args, args.config.resolve().parent / "selectors"))
            elif args.command == "validate":
                result = validate(root, verify_hash=not args.skip_hashes)
                print(json.dumps(result, indent=2, ensure_ascii=False))
                if not result["valid"]:
                    raise SystemExit(1)
            elif args.command == "privacy-audit":
                result = audit_tiki_privacy(root)
                print(json.dumps(result, indent=2, ensure_ascii=False))
                if not result["valid"]:
                    raise SystemExit(1)
            else:
                result = report(root, settings.targets)
                if args.command == "coverage":
                    result = {"coverage": result["coverage"], "imageCoverage": result["imageCoverage"]}
                elif args.command == "synthetic-plan":
                    result = {"catalogGenerationAllowed": False, "reason": "Frontier drain/pause is not proof all real sources are exhausted; catalog synthesis requires broader discovery and evidence", "privateDataPolicy": "synthetic only; use performance-run or generate-private with the benchmark config", "shortages": result["coverage"], "sources": result["sources"]}
                print(json.dumps(result, indent=2, ensure_ascii=False))
        except CollectorPaused as exc:
            # These are our fixed reason strings, never a browser/network exception.
            print(str(exc), flush=True)
            raise SystemExit(2) from None
        except KeyboardInterrupt:
            print("MANUAL_STOP: checkpoint saved; no source marked exhausted", flush=True)
            raise SystemExit(130) from None
