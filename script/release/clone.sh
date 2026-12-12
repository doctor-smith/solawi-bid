#!/usr/bin/env bash
# Run only on a fresh hosted runner. Never connect to a source database.
set -euo pipefail
umask 077
cd "$(git rev-parse --show-toplevel)"
tmp="${RUNNER_TEMP:?}/acceptance"
project="ra-${GITHUB_RUN_ID:?}-${GITHUB_RUN_ATTEMPT:?}"
compose() { docker compose -p "$project" -f "$tmp/compose.yml" "$@"; }
mysql() {
  compose exec -T solawi-bid_database mysql --user=root --batch --skip-column-names --binary-mode solawi-bid "$@"
}
case "$1" in
  cleanup)
    if [[ -f "$tmp/compose.yml" ]]; then
      compose down --volumes --remove-orphans
    fi
    rm -f "$tmp/mysql-error" "$tmp/compose.yml" "$tmp/clone.sql" "$tmp/before" "$tmp/after" "$tmp/check.sql"
    exit 0 ;;
  start) ;;
  *) exit 2 ;;
esac
mkdir -m 700 "$tmp"
[[ "$SNAPSHOT_SHA" =~ ^[0-9a-f]{64}$ && "$SNAPSHOT_URL" == https://* ]]
[[ "$DATA_SOURCE" == integration || "$DATA_SOURCE" == production-clone ]]
for component in frontend backend; do
  key="${component^^}_IMAGE"
  prefix="ghcr.io/${GITHUB_REPOSITORY,,}/$component@sha256:"
  [[ "${!key}" == "$prefix"* ]]
  digest="${!key}"
  [[ "${digest#"$prefix"}" =~ ^[a-f0-9]{64}$ ]]
done
curl --fail --silent --proto '=https' --max-time 300 --output "$tmp/clone.sql" "$SNAPSHOT_URL"
echo "$SNAPSHOT_SHA  $tmp/clone.sql" | sha256sum --check --status
unset SNAPSHOT_URL
# Derive an isolated stack from the existing E2E definition. Never run the
# ordinary init script against a clone. Bind the browser endpoints to loopback.
docker compose -f docker-compose.e2e.yml config --format json |
 jq --arg project "$project" '
 .name=$project | .networks={default:{internal:true}} |
 del(.services["solawi-bid_database"].volumes,.services["solawi-bid_database"].ports,
     .services["solawi-bid_backend"].container_name) |
 .services["solawi-bid_backend"].environment.JWT_SECRET=$project |
 .services |= with_entries(.value.networks={default:null} |
   if .value.ports then .value.ports[].host_ip="127.0.0.1" else . end)' > "$tmp/compose.yml"
compose up -d --wait --wait-timeout 180 solawi-bid_database
mysql < "$tmp/clone.sql" 2>"$tmp/mysql-error" || { echo "Clone import failed"; exit 1; }
rm "$tmp/clone.sql"
# Check all existing tables conservatively. New tables are allowed. Review
# legitimate count changes explicitly rather than silently accepting a loss.
mysql -e "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE' ORDER BY TABLE_NAME" |
 while read -r name; do
   [[ "$name" =~ ^[a-zA-Z0-9_]+$ ]]
   printf 'SELECT "%s", COUNT(*) FROM `%s`;\n' "$name" "$name"
 done > "$tmp/check.sql"
test -s "$tmp/check.sql"
mysql < "$tmp/check.sql" > "$tmp/before"
compose up -d --wait --wait-timeout 300
mysql < "$tmp/check.sql" > "$tmp/after"
if ! cmp -s "$tmp/before" "$tmp/after"; then
  echo 'INTEGRITY=failed' >> "$GITHUB_ENV"
  echo 'Review changed row counts after migration'
  exit 1
fi
echo 'INTEGRITY=passed' >> "$GITHUB_ENV"
