#!/usr/bin/env bash
# Open a local MySQL tunnel to the selected Solyton environment.
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 --env=P|Q|D" >&2
  exit 2
fi

case "$1" in
  --env=P) environment=P; local_port=3309 ;;
  --env=Q) environment=Q; local_port=3308 ;;
  --env=D) environment=D; local_port=3307 ;;
  *)
    echo "Usage: $0 --env=P|Q|D" >&2
    exit 2
    ;;
esac

database_ip=$(ssh drx@solyton.org \
  "docker inspect --format '{{with index .NetworkSettings.Networks \"solawi-bid-${environment}\"}}{{.IPAddress}}{{end}}' solawi-bid_database_${environment}")

if [[ ! "$database_ip" =~ ^([0-9]{1,3}\.){3}[0-9]{1,3}$ ]]; then
  echo "No valid IPv4 address found for environment $environment." >&2
  exit 1
fi

echo "Tunnel for $environment on 127.0.0.1:$local_port. Press Ctrl-C to stop."
exec ssh -N -o ExitOnForwardFailure=yes \
  -L "127.0.0.1:$local_port:$database_ip:3306" \
  drx@solyton.org
