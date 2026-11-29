import hashlib
import json
import re
from pathlib import Path


def inspect_backend(project: Path) -> dict:
    source = project / "Backend/demo/src/main/java"
    entities = []
    enums = []
    for path in sorted(source.rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        if re.search(r"^@Entity\b", text, re.M):
            name = re.search(r"public class (\w+)", text).group(1)
            table = re.search(r'@Table\(name\s*=\s*"([^"]+)"', text)
            entities.append({"entity": name, "table": table.group(1) if table else None, "fields": [{"javaType": kind, "name": field} for kind, field in re.findall(r"^\s*private\s+([\w<>?, ]+)\s+(\w+)\s*;", text, re.M)], "sourceFile": path.relative_to(project).as_posix(), "sourceSha256": hashlib.sha256(path.read_bytes()).hexdigest()})
        if re.search(r"public enum (\w+)", text):
            name = re.search(r"public enum (\w+)", text).group(1)
            enums.append({"enum": name, "values": re.findall(r"^\s+([A-Z][A-Z_]+)\s*[,;]?\s*$", text, re.M)})
    return {"entityCount": len(entities), "entities": entities, "enums": enums, "erdFiles": [path.relative_to(project).as_posix() for path in sorted((project / "Database-Design").rglob("*.puml"))], "backendModified": False}


def write_schema(project: Path, output: Path):
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(inspect_backend(project), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
