#!/usr/bin/env bash
set -euo pipefail
curl --fail --silent --show-error --max-time 20 https://18.119.160.98/actuator/health > /dev/null
/usr/local/sbin/flower-testing ps --format json | python3 -c '
import json, sys
raw = sys.stdin.read().strip()
items = json.loads(raw) if raw.startswith("[") else [json.loads(line) for line in raw.splitlines() if line]
assert len(items) == 5, "Expected five QA containers"
for item in items:
    assert item["State"] == "running" and item.get("Health") == "healthy", item["Service"] + " is not healthy"
'
openssl x509 -checkend 86400 -noout -in /opt/flower-details/shared/letsencrypt/live/testing-ip/fullchain.pem > /dev/null
test "$(df --output=pcent / | tail -n1 | tr -dc '0-9')" -lt 85
echo 'QA health, TLS and disk checks passed.'
