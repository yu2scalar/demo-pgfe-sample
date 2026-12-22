# common.sh - shared by setup-db.sh and drop-db.sh (sourced, not run).
# Reads setup/db.env (or DB_ENV), downloads the Schema Loader into .tools/, and writes its settings:
# the same storages and namespace mapping as cluster/multi-storage.properties.example.

HERE=$(cd "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)
ENVF=${DB_ENV:-$HERE/db.env}
[ -f "$ENVF" ] || { echo "no $ENVF (copy setup/db.env.example)" >&2; exit 1; }
. "$ENVF"
: "${DB_HOST:?}" "${DB_NAME:?}" "${DB_USER:?}" "${DB_PASSWORD:?}"
DB_PORT=${DB_PORT:-5432}
# the three namespaces: three schemas in the one database, and three storages of ScalarDB
NSS="customer inventory ordering"
# psql on the database, quiet; arguments are passed on
psql_db() {
  PGPASSWORD="$DB_PASSWORD" PGOPTIONS="-c client_min_messages=warning" psql -q -v ON_ERROR_STOP=1 \
    -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME" "$@"; }
# the tables of schema/import.json in the namespace <name>
tables_of() { jq -r --arg ns "$1" 'keys[] | select(startswith($ns + "."))' "$ROOT/schema/import.json"; }
# whether the table <namespace.table> is imported into ScalarDB
imported() {
  [ "$(psql_db -At -c "SELECT to_regclass('scalardb.metadata') IS NOT NULL")" = t ] &&
  [ "$(psql_db -At -c "SELECT count(*) FROM scalardb.metadata WHERE full_table_name = '$1'")" != 0 ]
}

TOOLS=$ROOT/.tools
SL_VERSION=3.20.2
SL_JAR=$TOOLS/scalardb-schema-loader-$SL_VERSION.jar
mkdir -p "$TOOLS"
[ -f "$SL_JAR" ] || curl -fsSL -o "$SL_JAR" \
  https://github.com/scalar-labs/scalardb/releases/download/v$SL_VERSION/scalardb-schema-loader-$SL_VERSION.jar

# The Schema Loader's settings, in a temporary file (mode 600, it holds the password) deleted at exit.
# $P = the settings, $E = a scratch schema file.
P=$(mktemp); chmod 600 "$P"; E=$(mktemp)
trap 'rm -f "$P" "$E"' EXIT
{ echo "scalar.db.transaction_manager=consensus-commit"
  echo "scalar.db.consensus_commit.isolation_level=READ_COMMITTED"
  echo "scalar.db.storage=multi-storage"
  echo "scalar.db.multi_storage.storages=customer,inventory,ordering"
  for ns in $NSS; do
    echo "scalar.db.multi_storage.storages.$ns.storage=jdbc"
    echo "scalar.db.multi_storage.storages.$ns.contact_points=jdbc:postgresql://$DB_HOST:$DB_PORT/$DB_NAME"
    echo "scalar.db.multi_storage.storages.$ns.username=$DB_USER"
    # a .properties file reads '\' as an escape
    echo "scalar.db.multi_storage.storages.$ns.password=${DB_PASSWORD//"\\"/"\\\\"}"
  done
  echo "scalar.db.multi_storage.namespace_mapping=customer:customer,inventory:inventory,ordering:ordering,coordinator:ordering"
  echo "scalar.db.multi_storage.default_storage=ordering"; } > "$P"
loader() { java -jar "$SL_JAR" --config "$P" "$@" 2>&1 | grep -E 'succeeded|already|ERROR|Exception' | grep -v -i password || true; }
