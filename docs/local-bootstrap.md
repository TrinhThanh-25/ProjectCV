# Local startup and data import

## Workflow

`compose.dev.yml` contains exactly three services:

- PostgreSQL 18 with a named volume.
- Backend built from the root Dockerfile. Backend Flyway runs schema migrations.
- Unmodified `localstack/localstack:4.14.0` (no custom build or disk-spooling patch).

There is no bootstrap service, importer image, Java migration helper image, or dataset
mount in Compose. `scripts/start-dev.sh` runs on the host (Bash on Linux/macOS or
Git Bash on Windows):

1. Run `docker compose -f compose.dev.yml up -d --build`.
2. Wait for backend startup and successful Flyway migrations.
3. Set up `.venv-import` and install `tools/requirements-import.txt`.
4. Stop backend while data is checked/imported.
5. Run `tools/import_data.py` on the host.
6. Start backend again only after successful import/checks.

If import fails, backend stays stopped. Checkpoints allow the next invocation to
resume. The script never resets the database, clears a bucket or truncates tables.

## Run

Prerequisites: Docker/Compose v2, Python 3.12+, Bash and curl. The existing source
must compile before the backend image can be built. The previously observed RoleService
interface/implementation compile issue is independent of this infrastructure refactor.

From the repository root:

```bash
bash scripts/start-dev.sh
```

On Windows Git Bash, if Python is available as `python` rather than `python3`:

```bash
PYTHON=python bash scripts/start-dev.sh
```

Crawler dataset files and original image bytes must be copied separately to a new
machine. They are not committed or included in Docker images. Defaults:

- Prepared JSONL: `data-collector/dataset/prepared-tiki-public`.
- Source images: `data-collector/dataset/tiki-public/images`.
- Local reports/checkpoints: `target/local-import` (not the dataset directory).

Override paths when needed:

```bash
bash scripts/start-dev.sh --dataset /path/to/prepared --source /path/to/source
```

To invoke only the import tool after infrastructure/schema are ready:

```bash
.venv-import/bin/python tools/import_data.py
# Windows:
.venv-import/Scripts/python.exe tools/import_data.py
```

When invoking only Python, stop the backend yourself during a partial import.

## Empty checks and reruns

- Missing bucket: create it, set private access and configure browser CORS.
- First import: database business data and bucket must both be empty. Flyway seed
  roles/permissions are allowed. Nonempty untracked targets cause an error.
- Same completed dataset: validate checkpoints/row counts, S3 marker and object count,
  then skip import.
- Interrupted import or missing S3 objects: resume using existing source-ID mappings
  and checkpoints; skip committed tables and matching images.
- Another dataset or unexpectedly missing imported DB rows: fail without reset.

The host tool connects only to loopback endpoints derived from DEV_* settings;
it ignores production DB_URL/S3_ENDPOINT. Existing importer libraries are reused
from `data-collector/scripts`; no crawler or cloud import is started.

## Local settings

Compose and the Python tool read literal DEV_* values from `.env` or exported environment
variables. Exported values take precedence. No production credentials are needed.

| Variable | Default |
|---|---|
| DEV_POSTGRES_PORT | 15433 |
| DEV_POSTGRES_USER | postgres |
| DEV_POSTGRES_PASSWORD | local-projectcv-only (local only) |
| DEV_BACKEND_PORT | 8080 |
| DEV_S3_PORT | 4567 |
| DEV_S3_REGION | ap-southeast-1 |
| DEV_S3_BUCKET | projectcv-images |
| DEV_FRONTEND_ORIGINS | http://localhost:5500,http://127.0.0.1:5500 |
| DEV_IMPORT_WORKERS | 16 |

S3 credentials are dummy `test`/`test`. Browser URLs use
`s3.localhost.localstack.cloud:4567`; the host importer uses `127.0.0.1:4567`.
Backend: http://localhost:8080. PostgreSQL: localhost:15433/projectcv.

## Important limitations

The unmodified LocalStack 4.14 image keeps small objects in RAM. Our earlier full
dataset run (231,442 images, 63.68 GiB) needed the now-removed disk-spooling patch
to fit the Docker RAM allocation. This simpler workflow does not solve that memory
limit or provide durable S3 persistence. A volume alone does not establish persistence.
Images uploaded later by users cannot be recovered from the crawler dataset.

Changing image in Compose can recreate LocalStack and lose its current S3 state.
This refactor changes files only: it does not replace running containers, remove
volumes, or repeat the full import. Preserve/export needed data before switching.

## Checks performed for this refactor

- Compose configuration resolves to exactly postgres/backend/localstack.
- Four isolated Python orchestration tests use mocked DB/S3: empty import, nonempty
  untracked database refusal, nonempty untracked bucket refusal, completed import skip.
- No live import or container replacement was used to validate this refactor.

```bash
python -m unittest discover -s tools -p test_import_data.py -v
```
