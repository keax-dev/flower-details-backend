#!/usr/bin/env bash
set -euo pipefail
[[ $EUID -eq 0 ]] || { echo 'Run through sudo.' >&2; exit 1; }
umask 077
backup=${1:?Supply the absolute path to a testing backup archive}
work=$(mktemp -d /opt/flower-details/backups/.restore-check-XXXXXX)
database=flower_restore_check_$(date +%s)
cleanup() {
  /usr/local/sbin/flower-testing exec -T postgres sh -c 'exec dropdb --if-exists -U "$POSTGRES_USER" "$1"' sh "$database"
  rm -rf -- "$work"
}
trap cleanup EXIT
tar -xzf "$backup" -C "$work" ./postgres.dump
/usr/local/sbin/flower-testing exec -T postgres sh -c 'exec createdb -U "$POSTGRES_USER" -T template0 "$1"' sh "$database"
/usr/local/sbin/flower-testing exec -T postgres sh -c 'exec pg_restore -U "$POSTGRES_USER" --exit-on-error -d "$1"' sh "$database" < "$work/postgres.dump"
/usr/local/sbin/flower-testing exec -T postgres sh -c 'exec psql -U "$POSTGRES_USER" -d "$1" -Atc "SELECT count(*) FROM flyway_schema_history WHERE success"' sh "$database"
echo 'Database backup restored successfully into an isolated temporary database.'
