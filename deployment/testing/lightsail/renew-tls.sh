#!/usr/bin/env bash
set -euo pipefail
exec 9>/run/flower-testing-tls.lock
flock -n 9 || exit 0
docker run --rm --memory=192m --cpus=0.5 \
  -v /opt/flower-details/shared/letsencrypt:/etc/letsencrypt \
  -v /opt/flower-details/shared/acme:/var/www/acme \
  --tmpfs /var/lib/letsencrypt --tmpfs /var/log/letsencrypt \
  flower-details-certbot:5.10.0-testing-20261122 \
  renew --quiet --no-random-sleep-on-renew
/usr/local/sbin/flower-testing exec -T gateway nginx -t
/usr/local/sbin/flower-testing exec -T gateway nginx -s reload
openssl x509 -checkend 86400 -noout -in /opt/flower-details/shared/letsencrypt/live/testing-ip/fullchain.pem
