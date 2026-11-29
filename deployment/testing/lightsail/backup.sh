#!/usr/bin/env bash
set -euo pipefail
umask 077
exec 9>/run/flower-testing-backup.lock
flock -n 9 || exit 0
base=/opt/flower-details/backups
stamp=$(date -u +%Y%m%d-%H%M%S)
install -d -m 0700 "$base"
work=$(mktemp -d "$base/.partial-XXXXXX")
trap 'rm -rf -- "$work"' EXIT
/usr/local/sbin/flower-testing exec -T postgres sh -c 'exec pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$work/postgres.dump"
/usr/local/sbin/flower-testing exec -T postgres sh -c 'exec pg_restore --list' < "$work/postgres.dump" > /dev/null
# Product uploads are copied separately; PostgreSQL uses a consistent transaction snapshot.
/usr/local/sbin/flower-testing exec -T app tar -C /app/uploads -czf - products > "$work/products.tgz"
/usr/local/sbin/flower-testing exec -T redis sh -c 'set -e; REDISCLI_AUTH="$REDIS_PASSWORD" redis-cli --rdb /data/backup.rdb >/dev/null 2>&1; test -s /data/backup.rdb; cat /data/backup.rdb; rm -f /data/backup.rdb' > "$work/redis.rdb"
cp /opt/flower-details/flower-details-backend/.env.testing "$work/env.testing"
tar -C /opt/flower-details/shared -czf "$work/tls.tgz" letsencrypt
tar -C "$work" -czf "$base/testing-$stamp.tgz" .
chmod 600 "$base/testing-$stamp.tgz"
find "$base" -maxdepth 1 -name 'testing-*.tgz' -type f -mtime +7 -delete
echo "Created QA backup testing-$stamp.tgz (local, root-only)."
