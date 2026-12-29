#!/bin/sh
# Applies the migration to a throwaway database and checks the rules.
# Needs a local Postgres with PostGIS and the usual PG* environment variables.
set -eu
cd "$(dirname "$0")"
db=towalong_rules_test
dropdb --if-exists "$db"
createdb -T template0 "$db"
trap 'dropdb --if-exists "$db"' EXIT
psql -q -v ON_ERROR_STOP=1 -d "$db" -f supabase_stub.sql -f ../migrations/*.sql -f rules.sql
