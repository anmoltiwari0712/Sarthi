"""Check project-owned environment configuration against its public example."""
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "docker-compose.yml").read_text()
variables = set(re.findall(r"\$\{([A-Z][A-Z0-9_]+)", source))
for path in (root / "server").rglob("*.py"):
    variables.update(re.findall(r'os\.(?:environ\.get\(|getenv\(|environ\[)["\']([A-Z][A-Z0-9_]+)', path.read_text()))
documented = {line.split("=", 1)[0] for line in (root / ".env.example").read_text().splitlines() if "=" in line}
if variables != documented:
    raise SystemExit(f"Environment example differs: {sorted(variables ^ documented)}")
print("All configuration variables documented.")
