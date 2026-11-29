#!/usr/bin/env bash
set -euo pipefail
[[ $EUID -eq 0 ]] || { echo 'Run through sudo.' >&2; exit 1; }
base=/opt/flower-details/flower-details-backend/deployment/testing/lightsail
install -m 0755 "$base/flower-testing" /usr/local/sbin/flower-testing
for script in renew-tls backup health; do
  bash -n "$base/$script.sh"
  install -m 0700 "$base/$script.sh" "/usr/local/sbin/flower-testing-$script"
done
for task in renew-tls backup health; do
  cat > "/etc/systemd/system/flower-testing-$task.service" <<EOF
[Unit]
Description=Flower Details QA $task
Requires=docker.service
After=docker.service network-online.target
Wants=network-online.target
[Service]
Type=oneshot
User=root
UMask=0077
ExecStart=/usr/local/sbin/flower-testing-$task
Nice=10
TimeoutStartSec=600
EOF
done
cat > /etc/systemd/system/flower-testing-renew-tls.timer <<'EOF'
[Unit]
Description=Renew short-lived QA IP TLS certificate every six hours
[Timer]
OnBootSec=3min
OnUnitActiveSec=6h
RandomizedDelaySec=10min
Persistent=true
[Install]
WantedBy=timers.target
EOF
cat > /etc/systemd/system/flower-testing-backup.timer <<'EOF'
[Unit]
Description=Back up QA database, uploads, Redis and configuration daily
[Timer]
OnCalendar=*-*-* 03:15:00 UTC
RandomizedDelaySec=5min
Persistent=true
[Install]
WantedBy=timers.target
EOF
cat > /etc/systemd/system/flower-testing-health.timer <<'EOF'
[Unit]
Description=Check QA health, TLS expiry and disk every five minutes
[Timer]
OnBootSec=5min
OnUnitActiveSec=5min
[Install]
WantedBy=timers.target
EOF
systemctl daemon-reload
systemctl enable --now flower-testing-renew-tls.timer flower-testing-backup.timer flower-testing-health.timer
systemctl list-timers 'flower-testing-*' --no-pager
