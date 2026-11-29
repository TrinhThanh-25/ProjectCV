#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

command -v docker >/dev/null || { echo 'Docker is required' >&2; exit 1; }
command -v curl >/dev/null || { echo 'curl is required' >&2; exit 1; }
python_cmd="${PYTHON:-python3}"
command -v "$python_cmd" >/dev/null || { echo 'Python 3.12+ is required; set PYTHON if necessary' >&2; exit 1; }
"$python_cmd" -c 'import sys; sys.exit(0 if sys.version_info >= (3,12) else "Python 3.12+ is required")'
compose=(docker compose -f compose.dev.yml)

# Build backend, start all three services; Flyway runs inside the backend.
echo 'Using unmodified LocalStack 4.14: small images use RAM; this does not provide durable S3 persistence.'
"${compose[@]}" up -d --build
echo 'Waiting for backend startup and Flyway migrations...'
ready=false
for ((attempt=0; attempt<120; attempt++)); do
    port="$("${compose[@]}" port backend 8080)"
    if curl --noproxy '*' -fsS "http://${port}/api/csrf" -o /dev/null 2>/dev/null; then
        ready=true
        break
    fi
    sleep 2
done
if [[ "$ready" != true ]]; then
    "${compose[@]}" logs --tail 30 backend >&2
    echo 'Backend did not become ready; data import was not started' >&2
    exit 1
fi

if [[ -x .venv-import/Scripts/python.exe ]]; then
    importer=.venv-import/Scripts/python.exe
elif [[ -x .venv-import/bin/python ]]; then
    importer=.venv-import/bin/python
else
    "$python_cmd" -m venv .venv-import
    if [[ -f .venv-import/Scripts/python.exe ]]; then
        importer=.venv-import/Scripts/python.exe
    else
        importer=.venv-import/bin/python
    fi
fi
"$importer" -m pip install -r tools/requirements-import.txt

# Do not serve partial data. On failure, leave backend stopped and retain checkpoints.
"${compose[@]}" stop backend
"$importer" tools/import_data.py "$@"
"${compose[@]}" start backend
echo 'Local development environment is ready.'
