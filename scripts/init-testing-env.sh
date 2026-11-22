#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."

if [[ -e .env.testing ]]; then
  echo '.env.testing already exists; refusing to overwrite secrets.' >&2
  exit 1
fi
domain="${1:-}"
if [[ -n "$domain" && ! "$domain" =~ ^[a-zA-Z0-9]([a-zA-Z0-9.-]*[a-zA-Z0-9])?$ ]]; then
  echo 'Supply a hostname only, without scheme, path or port.' >&2
  exit 1
fi
command -v openssl >/dev/null
umask 077
postgres_password="$(openssl rand -hex 24)"
app_password="$(openssl rand -hex 24)"
redis_password="$(openssl rand -hex 24)"
jwt_secret="$(openssl rand -hex 48)"
set -o noclobber
while IFS= read -r line || [[ -n "$line" ]]; do
  line="${line%$'\r'}"
  case "$line" in
    TEST_DOMAIN=*) printf 'TEST_DOMAIN=%s\n' "$domain" ;;
    POSTGRES_PASSWORD=*) printf 'POSTGRES_PASSWORD=%s\n' "$postgres_password" ;;
    DB_APP_PASSWORD=*) printf 'DB_APP_PASSWORD=%s\n' "$app_password" ;;
    REDIS_PASSWORD=*) printf 'REDIS_PASSWORD=%s\n' "$redis_password" ;;
    JWT_SECRET=*) printf 'JWT_SECRET=%s\n' "$jwt_secret" ;;
    *) printf '%s\n' "$line" ;;
  esac
done < .env.testing.example > .env.testing
chmod 600 .env.testing
echo 'Created .env.testing with independent random secrets. No secrets were printed.'
if [[ -z "$domain" ]]; then
  echo 'Pending: set TEST_DOMAIN before starting Docker Compose.'
fi
