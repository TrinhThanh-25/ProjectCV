# Local PostgreSQL and LocalStack import

Run commands from the repository root. This loader only permits loopback endpoints.
Install its optional dependencies with `data-collector/.venv/Scripts/python.exe -m pip install -e "data-collector[etl]"`.

Infrastructure:

```powershell
docker compose --env-file Backend/demo/.env -f data-collector/etl/compose.local.yml up -d
```

PostgreSQL uses `localhost:15432/projectcv` because Windows blocks binding 5432
on this machine. Backend local `.env` and `application-local.properties` use 15432.
Credentials remain in the gitignored backend `.env`, never in the scripts or reports.
Docker volumes are separate from the source crawler dataset.
PostgreSQL has 512 MB shared memory for parallel verification queries.

Flyway V1–V5 must be applied before import. The initial import used the backend's
own Flyway dependencies and `etl/Migrate.java`, preserving Flyway schema history.
To reconstruct the migration classpath, run this from `Backend/demo`:

```powershell
.\mvnw.cmd dependency:build-classpath "-Dmdep.outputFile=target/etl-classpath.txt" "-DincludeScope=runtime"
```

`etl/Migrate.java` requires DB_URL, DB_USERNAME, DB_PASSWORD and MIGRATIONS_PATH
in its process environment. Run it using Java 25 with the generated classpath.
Do not print environment files or put passwords on command lines.

Import or resume:

```powershell
data-collector/.venv/Scripts/python.exe -u data-collector/scripts/import_prepared_dataset.py --dataset data-collector/dataset/prepared-tiki-public --env-file Backend/demo/.env --workers 16
```

- Compute a content fingerprint over all prepared JSONL files.
- Reserve sequence IDs and persist source-to-database mappings in schema `etl`.
- Upload verified SHA-256 content to a separate S3 prefix for this fingerprint.
- Import each table with COPY in a transaction. A failed table rolls back; already
  committed tables have a checkpoint. There is no truncate, delete or ID overwrite.
- Resolve USER roles by name using V4 seed and preserve repeated image positions.
- Check row/object counts and write `import-report.json` on successful completion.
- Final report paths, logs and SQLite upload checkpoints live in the ignored dataset.

This is resumable, not a single transaction over PostgreSQL and S3. Do not serve a
partially imported dataset. Schema `etl`, prepared files and the source image pool
must be retained to resume or restore the same import.

The local image is based on Community LocalStack 4.14.0. Its hardcoded S3 RAM
spooling threshold is reduced from 512 KB to one byte in Dockerfile.localstack,
so hundreds of thousands of small images are file-backed instead of exhausting RAM.
No licensing checks or persistence features are modified.
It runs without an auth token. Its S3 state
was experimentally found not to survive a restart with this setup, despite a
mounted volume. After restarting LocalStack, rerun the loader: it checks remote
objects, uploads missing ones again, and skips committed PostgreSQL tables.
Do not treat the volume or local upload checkpoint alone as S3 persistence.
Do not restart LocalStack during import. For persistent current LocalStack,
configure an officially supported authenticated distribution separately.

The bucket has browser CORS for localhost/127.0.0.1 port 5500; change that list if
the frontend uses another origin. CORS is applied to the selected local bucket.
No AWS endpoint, real payment gateway, production database or raw crawler file
is modified by this pipeline.

Run post-import checks:

```powershell
data-collector/.venv/Scripts/python.exe data-collector/scripts/verify_local_import.py --dataset data-collector/dataset/prepared-tiki-public --env-file Backend/demo/.env
```

This checks persisted buyer/shop relationships, monetary totals, inventory,
variant coverage, full text lengths, repeated image positions, and five S3
downloads/presigned GET round trips with SHA-256 and MIME verification.
