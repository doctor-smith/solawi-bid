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
start_relay() {
# Internal bridges do not publish Docker ports. Relay only from runner loopback.
ip_of() {
  docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$(compose ps -q "solawi-bid_$1")"
}
front=$(ip_of frontend)
back=$(ip_of backend)
[[ "$front" =~ ^[0-9.]+$ && "$back" =~ ^[0-9.]+$ ]]
python3 - "$front" "$back" > "$tmp/relay.log" 2>&1 <<'PY' &
import asyncio, sys

async def pipe(reader, writer):
    try:
        while chunk := await reader.read(65536):
            writer.write(chunk)
            await writer.drain()
    finally:
        writer.close()

async def relay(reader, writer, host, port):
    remote, target = await asyncio.open_connection(host, port)
    await asyncio.gather(pipe(reader, target), pipe(remote, writer))

async def main():
    front = await asyncio.start_server(lambda r,w: relay(r,w,sys.argv[1],80), '127.0.0.1', 8080)
    back = await asyncio.start_server(lambda r,w: relay(r,w,sys.argv[2],8080), '127.0.0.1', 8081)
    await asyncio.gather(front.serve_forever(), back.serve_forever())

asyncio.run(main())
PY
echo "$!" > "$tmp/relay.pid"
curl -fsS --retry 5 --retry-connrefused --max-time 10 http://127.0.0.1:8080/login >/dev/null
curl -fsS --max-time 10 -X OPTIONS -H 'Access-Control-Request-Method: POST' -H 'Origin: http://localhost' http://127.0.0.1:8081/login >/dev/null
}
domain_snapshot() {
  python3 script/release/domains.py sql "${@:2}" | mysql | python3 script/release/domains.py digest > "$tmp/domains-$1"
}
case "$1" in
  cleanup)
    if [[ -f "$tmp/relay.pid" ]]; then
      kill "$(cat "$tmp/relay.pid")" 2>/dev/null || true
      rm -f "$tmp/relay.pid" "$tmp/relay.log"
    fi
    if [[ -f "$tmp/compose.yml" ]]; then
      compose down --volumes --remove-orphans
    fi
    rm -f "$tmp"/startup-{before,after,added}
    rm -f "$tmp"/domains-{source,restored,migrated}
    rm -f "$tmp/mysql-error" "$tmp/compose.yml" "$tmp/clone.sql" "$tmp/before" "$tmp/after" "$tmp/check.sql"
    exit 0 ;;
  rehearse) [[ "$DATA_SOURCE" == synthetic ]] ;;
  start) [[ "$DATA_SOURCE" == production-clone ]] ;;
  *) exit 2 ;;
esac
mkdir -m 700 "$tmp"
clone_owner=
for component in frontend backend; do
  key="${component^^}_IMAGE"
  prefix="ghcr.io/${GITHUB_REPOSITORY,,}/$component@sha256:"
  [[ "${!key}" == "$prefix"* ]]
  digest="${!key}"
  [[ "${digest#"$prefix"}" =~ ^[a-f0-9]{64}$ ]]
done
if [[ "$1" == start && "${INT_HANDOFF:-false}" == true ]]; then
  [[ "$DATA_SOURCE" == production-clone && "$SNAPSHOT_SHA" =~ ^[0-9a-f]{64}$ ]]
  # Keep the backend bootstrap bound to the same pseudonymized login as the suite.
  [[ -n "$TEST_USER" && "$TEST_USER" != *'$'* ]]
  clone_owner=$TEST_USER
  mv "$RUNNER_TEMP/verified-production.sql" "$tmp/clone.sql"
elif [[ "$1" == start ]]; then
  [[ "$SNAPSHOT_SHA" =~ ^[0-9a-f]{64}$ && "$SNAPSHOT_URL" == https://* ]]
  curl --fail --silent --proto '=https' --max-time 300 --output "$tmp/clone.sql" "$SNAPSHOT_URL"
  unset SNAPSHOT_URL
fi
# Derive an isolated stack from the existing E2E definition. Never run the
# ordinary init script against a clone. Bind the browser endpoints to loopback.
docker compose -f docker-compose.e2e.yml config --format json |
 jq --arg project "$project" --arg owner "${clone_owner:-}" '
 if $owner != "" then .services["solawi-bid_backend"].environment.APPLICATION_OWNER_USERNAME=$owner else . end |
 .services["solawi-bid_backend"].environment.APPLICATION_OWNER_PASSWORD |= gsub("[$]"; "$") |
 .name=$project | .networks={default:{internal:true}} |
 del(.services["solawi-bid_database"].volumes,.services["solawi-bid_database"].ports,
     .services["solawi-bid_backend"].container_name) |
 .services["solawi-bid_backend"].environment.JWT_SECRET=($project + "-isolated-test-only") |
 .services |= with_entries(.value.networks={default:null} |
   del(.value.ports))' > "$tmp/compose.yml"
if [[ "$1" == rehearse ]]; then
  echo '::group::Initialize synthetic source and export schema and rows'
  compose up -d --quiet-pull --wait --wait-timeout 300 || {
    compose logs --no-color solawi-bid_backend | grep -Ei 'Exception|Caused by:|ERROR' | tail -15 | cut -c1-220
    exit 1
  }
  start_relay
  ./gradlew :e2e:test --tests '*CreateAuctionWorkflowTest' --tests '*PaymentMandateAuthorizationWorkflowTest' \
    -PignoreFailuresInTests=false --no-daemon
  kill "$(cat "$tmp/relay.pid")"
  rm "$tmp/relay.pid"
  compose stop solawi-bid_frontend solawi-bid_backend
  mysql < script/release/rehearsal.sql
  domain_snapshot source
  compose exec -T solawi-bid_database mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF solawi-bid > "$tmp/clone.sql"
  test -s "$tmp/clone.sql"
  SNAPSHOT_SHA=$(sha256sum "$tmp/clone.sql" | cut -d' ' -f1)
  echo "SNAPSHOT_SHA=$SNAPSHOT_SHA" >> "$GITHUB_ENV"
  compose down --volumes --remove-orphans
  echo '::endgroup::'
fi
echo "$SNAPSHOT_SHA  $tmp/clone.sql" | sha256sum --check --status
compose up -d --wait --wait-timeout 180 solawi-bid_database
mysql < "$tmp/clone.sql" 2>"$tmp/mysql-error" || { echo "Clone import failed"; exit 1; }
if [[ "$1" == start && "${INT_HANDOFF:-false}" == true ]]; then
  affected=$(python3 script/release/int_snapshot.py "$tmp/clone.sql" | mysql 2>"$tmp/mysql-error")
  [[ "$affected" == 1 ]] || { echo "Smoke identity not uniquely restored"; exit 1; }
  unset TEST_USER TEST_USER_PASSWORD
  owner_id=$(tail -n 1 "$tmp/clone.sql" | sed -n 's/^-- smoke-id //p')
  [[ "$owner_id" =~ ^([A-F0-9]{32}|[A-F0-9]{72})$ ]]
fi
rm "$tmp/clone.sql"
# Check all existing tables conservatively. New tables are allowed. Review
# legitimate count changes explicitly rather than silently accepting a loss.
mysql -e "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE' ORDER BY TABLE_NAME" |
 while read -r name; do
   [[ "$name" =~ ^[a-zA-Z0-9_.\ -]+$ ]] || { echo "Unsupported table identifier" >&2; exit 1; }
   printf 'SELECT "%s", COUNT(*) FROM `%s`;\n' "$name" "$name"
 done > "$tmp/check.sql"
test -s "$tmp/check.sql" || { echo "Snapshot contains no tables"; exit 1; }
echo "Checking $(wc -l < "$tmp/check.sql") tables"
mysql < "$tmp/check.sql" > "$tmp/before"
if [[ -n "$clone_owner" ]]; then
  python3 script/release/startup.py sql "$owner_id" before | mysql > "$tmp/startup-before"
fi
domain_snapshot restored
compose up -d --quiet-pull --wait --wait-timeout 300 || {
  if [[ "$1" == rehearse ]]; then
    compose logs --no-color solawi-bid_backend | grep -Ei 'Exception|Caused by:|ERROR' | tail -15 | cut -c1-220
  fi
  exit 1
}
mysql < "$tmp/check.sql" > "$tmp/after"
if [[ -n "$clone_owner" ]]; then
  python3 script/release/startup.py sql "$owner_id" after | mysql > "$tmp/startup-after"
  if ! python3 script/release/startup.py "$tmp" > "$tmp/startup-added"; then
    echo 'INTEGRITY=failed' >> "$GITHUB_ENV"
    exit 1
  fi
  domain_snapshot migrated "$tmp/startup-added"
  rm -f "$tmp"/startup-{before,after,added}
else
  domain_snapshot migrated
  if ! cmp -s "$tmp/before" "$tmp/after"; then
    echo 'INTEGRITY=failed' >> "$GITHUB_ENV"
    echo 'Review changed row counts after migration'
    exit 1
  fi
fi
start_relay
echo 'INTEGRITY=passed' >> "$GITHUB_ENV"
