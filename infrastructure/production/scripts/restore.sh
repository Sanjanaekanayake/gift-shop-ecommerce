#!/bin/sh
# Restores a database dump. Run on the server from infrastructure/production:
#
#   scripts/restore.sh backups/aachis-20261204-2000.dump --test    restore into a scratch database
#                                                                  "aachis_restore_test" and count rows
#   scripts/restore.sh backups/aachis-20261204-2000.dump --live    replace the live database (stops the
#                                                                  backend while restoring)
#
# Do the --test restore once a month (see docs/DEPLOYMENT.md): a backup is only good if it restores.
set -eu

dump="${1:?give the dump file, e.g. backups/aachis-20261204-2000.dump}"
mode="${2:---test}"
[ -f "$dump" ] || { echo "No such file: $dump" >&2; exit 1; }

psql() { docker compose exec -T database psql -U aachis -v ON_ERROR_STOP=1 "$@"; }

case "$mode" in
  --test)
    psql -d postgres -c "DROP DATABASE IF EXISTS aachis_restore_test" -c "CREATE DATABASE aachis_restore_test"
    docker compose exec -T database pg_restore -U aachis --no-owner -d aachis_restore_test < "$dump"
    psql -d aachis_restore_test -c "
      SELECT (SELECT count(*) FROM orders) AS orders,
             (SELECT count(*) FROM products) AS products,
             (SELECT max(placed_at) FROM orders) AS latest_order,
             (SELECT max(version) FROM flyway_schema_history) AS schema_version;"
    psql -d postgres -c "DROP DATABASE aachis_restore_test"
    echo "Restore test finished: the numbers above came from the backup."
    ;;
  --live)
    printf 'This replaces the LIVE database with %s. Type RESTORE to continue: ' "$dump"
    read -r answer
    [ "$answer" = "RESTORE" ] || { echo "Stopped."; exit 1; }
    docker compose stop backend
    docker compose exec -T database pg_restore -U aachis --no-owner --clean --if-exists -d aachis < "$dump"
    docker compose start backend
    echo "Live database restored from $dump."
    ;;
  *)
    echo "Use --test or --live" >&2
    exit 1
    ;;
esac
