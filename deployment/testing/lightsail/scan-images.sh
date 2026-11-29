#!/usr/bin/env bash
set -euo pipefail
[[ $EUID -eq 0 ]] || { echo 'Run through sudo.' >&2; exit 1; }
install -d -m 0700 /opt/flower-details/security-reports
scanner=aquasec/trivy@sha256:8f6bb947dbc528902e11f2f5be52f7b519f6a39d5d148f41166f2040499768fb
declare -A images=(
  [backend]=flower-details-backend:testing-9e41114
  [frontend]=flower-details-frontend:testing-20261122
  [nginx]=flower-details-nginx:testing-20261122
  [postgres]=flower-details-postgres:16.16-testing-20261122
  [redis]=redis:7.4-alpine@sha256:7f7d30b7fdd09467bac58198a1f166dd69789d348d4fe859cccb20e0cf287fbe
  [certbot]=flower-details-certbot:5.10.0-testing-20261122
)
scan_names=(backend frontend nginx postgres redis certbot)
if (( $# )); then scan_names=("$@"); fi
for name in "${scan_names[@]}"; do
  docker run --rm --memory=384m --memory-swap=1g --cpus=0.5 \
    -v /var/run/docker.sock:/var/run/docker.sock:ro \
    -v flower-security-trivy:/root/.cache \
    -v /opt/flower-details/security-reports:/reports \
    "$scanner" image --quiet --timeout 20m --scanners vuln --severity HIGH,CRITICAL \
    --format json --output "/reports/$name.json" "${images[$name]}"
  echo "Scanned $name."
done
python3 - <<'PY'
import json
import subprocess
from pathlib import Path
total = 0
reports = sorted(Path('/opt/flower-details/security-reports').glob('*.json'))
assert {path.stem for path in reports} == {'backend', 'frontend', 'nginx', 'postgres', 'redis', 'certbot'}, 'Missing image reports'
for path in reports:
    report = json.loads(path.read_text())
    current = subprocess.check_output(['docker', 'image', 'inspect', '--format', '{{.Id}}', report['ArtifactName']], text=True).strip()
    assert current == report['Metadata']['ImageID'], f'{path.stem}: image changed; repeat the scan'
    findings = [item for result in report.get('Results', []) for item in result.get('Vulnerabilities', [])]
    total += len(findings)
    print(f'{path.stem}: {len(findings)} HIGH/CRITICAL findings')
    for item in findings:
        print(item['VulnerabilityID'], item['PkgName'], item['InstalledVersion'], '->', item.get('FixedVersion', 'no fix published'))
raise SystemExit(1 if total else 0)
PY
