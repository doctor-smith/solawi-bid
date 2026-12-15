#!/usr/bin/env bash
# Install the operator-provided package over the existing Staging SSH connection.
set -euo pipefail
umask 077
[[ "$GITHUB_REF" == refs/heads/main && "$GITHUB_REPOSITORY" == doctor-smith/solawi-bid ]]
[[ "$SERVER_ADDRESS" =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]*$ && "$SERVER_USER" =~ ^[a-zA-Z_][a-zA-Z0-9_-]*$ ]]
[[ -n "$SERVER_KEY" && -n "$Q_KNOWN_HOSTS" && "$Q_ADAPTER_SHA256" =~ ^[a-f0-9]{64}$ ]]
key=$SERVER_KEY
package=$Q_ADAPTER_B64
unset SERVER_KEY Q_ADAPTER_B64
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
printf '%s\n' "$key" > "$work/key"
unset key
printf '%s\n' "$Q_KNOWN_HOSTS" > "$work/hosts"
printf '%s' "$package" | base64 --decode > "$work/adapter.tar.gz"
unset package
echo "$Q_ADAPTER_SHA256  $work/adapter.tar.gz" | sha256sum --check --status
# Only a pinned package is sent. Neither its contents nor remote diagnostics
# are written to the public workflow log.
ssh -T -F /dev/null -i "$work/key" -o BatchMode=yes -o IdentitiesOnly=yes \
  -o StrictHostKeyChecking=yes -o GlobalKnownHostsFile=/dev/null \
  -o "UserKnownHostsFile=$work/hosts" -o ConnectTimeout=15 "$SERVER_USER@$SERVER_ADDRESS" \
  'sudo -n bash -c '\''set -eu; umask 077; d=$(mktemp -d); trap "rm -rf $d" EXIT; cd "$d"; tar xzf -; bash tools/release_contract/install_q.sh'\''' \
  < "$work/adapter.tar.gz" > "$work/result" 2> "$work/error" || {
    echo "::error::INT adapter installation failed. Check the trusted package, pinned host and server prerequisites."
    exit 1
  }
# Export only the canonical Ed25519 public key for independent verification.
tail -n 3 "$work/result" | openssl pkey -pubin -outform DER > "$work/public.der" 2>/dev/null
[[ $(wc -c < "$work/public.der") == 44 ]]
openssl pkey -pubin -inform DER -in "$work/public.der" -outform PEM
printf 'Producer public key SHA-256: '
sha256sum "$work/public.der" | cut -d' ' -f1

# A plain installer call remains available for initial policy review.
if [[ ${1:-} == export ]]; then
  [[ "$GITHUB_SHA" =~ ^[0-9a-f]{40}$ && "$GITHUB_RUN_ID" =~ ^[1-9][0-9]*$ && "$GITHUB_RUN_ATTEMPT" =~ ^[1-9][0-9]*$ ]]
  ssh -T -F /dev/null -i "$work/key" -o BatchMode=yes -o IdentitiesOnly=yes \
    -o StrictHostKeyChecking=yes -o GlobalKnownHostsFile=/dev/null \
    -o "UserKnownHostsFile=$work/hosts" -o ConnectTimeout=15 "$SERVER_USER@$SERVER_ADDRESS" \
    "cd /opt/solyton-ops && sudo -n /usr/bin/python3 -EsB -m tools.release_contract.production_export export $GITHUB_SHA $GITHUB_RUN_ID $GITHUB_RUN_ATTEMPT" \
    </dev/null >"$work/stages" 2>"$work/diagnostics" || {
      echo "::error::Production clone preparation failed after INT smoke. Check host policy, adapter and restore."
      grep -Ex 'P export: (consistent application dump|verified application backup|schema approval check|masking|isolated restore and table counts|encryption and signature)' "$work/stages" || true
      exit 1
    }
fi
