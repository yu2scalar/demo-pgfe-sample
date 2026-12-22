#!/usr/bin/env bash
# setup-db.sh - make the sample's tables in the database and import them into ScalarDB. Run it before
# adding the storages to ScalarDB Cluster (README.md, step 2).
#
#   1. the tables: schema/<namespace>.sql (plain PostgreSQL DDL, psql), one schema per namespace,
#      and the sample data: schema/seed/<namespace>.sql, only into a table not imported into ScalarDB yet
#   2. import them into ScalarDB, and the coordinator table (ScalarDB Schema Loader, with the same
#      storages and namespace mapping as cluster/multi-storage.properties.example)
#
# Settings: setup/db.env (from setup/db.env.example). Needs psql, java (17 or later), curl and jq.
# The Schema Loader is downloaded into .tools/ the first time.
# Every step can be run again: existing tables are kept, and a table already imported is reported
# (DB-CORE-10052: the table already exists) and left as it is. The sample data goes in only the first
# time; to start again, run setup/drop-db.sh.
# SEED=0: no sample data.
set -euo pipefail
. "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")/common.sh"

echo "== 1. tables"
for ns in $NSS; do
  psql_db -f "$ROOT/schema/$ns.sql"
  echo "$ns: schema/$ns.sql"
done
if [ "${SEED:-1}" = 0 ]; then
  echo "sample data: skipped (SEED=0)"
else
  for ns in $NSS; do
    seed=$ROOT/schema/seed/$ns.sql
    [ -f "$seed" ] || continue
    done_already=
    for t in $(tables_of $ns); do imported "$t" && done_already=$t; done
    if [ -n "$done_already" ]; then
      echo "$ns: sample data skipped ($done_already is already imported into ScalarDB)"
    else
      psql_db -f "$seed"
      echo "$ns: sample data, schema/seed/$ns.sql"
    fi
  done
fi

echo "== 2. import into ScalarDB, coordinator"
# one table at a time, so that a table already imported does not stop the others
for t in $(jq -r 'keys[]' "$ROOT/schema/import.json"); do
  jq --arg t "$t" '{($t): .[$t]}' "$ROOT/schema/import.json" > "$E"
  loader --schema-file "$E" --import
done
echo '{}' > "$E"
loader --schema-file "$E" --coordinator
echo "setup-db OK. Next: add the storages to ScalarDB Cluster and restart it (README.md, step 3)."
