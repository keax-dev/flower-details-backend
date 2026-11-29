#!/usr/bin/env bash
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
if ! swapon --show | grep -q /swapfile; then
  if [[ ! -e /swapfile ]]; then
    fallocate -l 2G /swapfile
    chmod 600 /swapfile
    mkswap /swapfile
  fi
  swapon /swapfile
  grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi
printf 'vm.swappiness=10\nvm.vfs_cache_pressure=50\n' > /etc/sysctl.d/90-flower-testing.conf
sysctl --system >/dev/null
apt-get update
apt-get install -y ca-certificates curl gnupg ufw unattended-upgrades openssl git
install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc
cat > /etc/apt/sources.list.d/docker.sources <<'EOF'
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: noble
Components: stable
Architectures: amd64
Signed-By: /etc/apt/keyrings/docker.asc
EOF
apt-get update
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
apt-get upgrade -y
install -d -m 0755 /etc/docker
cat > /etc/docker/daemon.json <<'EOF'
{"log-driver":"json-file","log-opts":{"max-size":"10m","max-file":"3"},"live-restore":true}
EOF
systemctl enable --now docker
systemctl restart docker
ufw default deny incoming
ufw default allow outgoing
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable
cat > /etc/ssh/sshd_config.d/00-flower-security.conf <<'EOF'
PasswordAuthentication no
KbdInteractiveAuthentication no
PermitRootLogin no
MaxAuthTries 3
X11Forwarding no
EOF
sshd -t
systemctl reload ssh
mkdir -p /etc/systemd/journald.conf.d
printf '[Journal]\nSystemMaxUse=150M\nMaxRetentionSec=14day\n' > /etc/systemd/journald.conf.d/flower.conf
systemctl restart systemd-journald
install -d -o ubuntu -g ubuntu -m 0750 /opt/flower-details
install -d -m 0700 /opt/flower-details/shared /opt/flower-details/backups
install -d -m 0755 /opt/flower-details/shared/acme
docker version --format '{{.Server.Version}}'
docker compose version
free -m
ufw status
