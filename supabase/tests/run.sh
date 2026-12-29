#!/bin/sh
# Applies the migrations to a throwaway database and checks the rules.
# Needs a local Postgres with PostGIS and the usual PG* environment variables.
set -eu
cd "$(dirname "$0")"
db=towalong_rules_test
dropdb --if-exists "$db"
createdb -T template0 "$db"
trap 'dropdb --if-exists "$db"' EXIT
run() { psql -q -v ON_ERROR_STOP=1 -d "$db" -f "$1"; }
run supabase_stub.sql
for migration in ../migrations/*.sql; do run "$migration"; done
run rules.sql
