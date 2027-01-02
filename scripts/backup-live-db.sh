#!/usr/bin/env bash
# Saves a copy of the live database on your computer, then proves the copy works.
# It only reads the live database, and it never touches your local one.
#
# Run it in Git Bash, from the project folder, with your local database running:
#   bash scripts/backup-live-db.sh

cd "$(dirname "$0")/.." || exit 1
source scripts/live-db-common.sh

NAME="live_backup_$(date +%Y-%m-%d_%H%M%S).sql"
BACKUP="backup/$NAME"
UNFINISHED="backup/unfinished_$NAME"     # it gets its real name only after it's been tested
CHECK="menu-planner-backup-check-$$"     # a temporary database, deleted at the end

step() {
  echo
  echo "------------------------------------------------------------"
  echo "STEP $1 of 3: $2"
  echo "------------------------------------------------------------"
}

clean_up() {
  docker stop "$CHECK" > /dev/null 2>&1
  rm -f "$UNFINISHED"
}

# fail "message": says what went wrong and stops
fail() {
  echo
  echo "NO BACKUP WAS SAVED. $1"
  echo "The live database wasn't changed, and your older backups are still there."
  exit 1
}

check_psql() {
  docker exec -i "$CHECK" psql -X -h 127.0.0.1 -U postgres "$@"
}

echo "This saves a copy of your live database on this computer, and tests it."
echo "The live site keeps working the whole time."
check_local_is_running
trap clean_up EXIT
trap 'exit 1' INT TERM

step 1 "Connect to the live database"
ask_for_live_details "menu_planner" "menu_app"
test_live_connection
[ "$TABLES" = "0" ] && fail "That database is empty. Check that you used menu_planner, not defaultdb."

step 2 "Save the copy"
echo "Saving..."
if ! docker exec -e PGHOST -e PGPORT -e PGDATABASE -e PGUSER -e PGPASSWORD -e PGSSLMODE -e PGCONNECT_TIMEOUT \
    "$LOCAL" pg_dump --no-owner --no-acl > "$UNFINISHED" \
    || ! grep -q "PostgreSQL database dump complete" "$UNFINISHED"; then
  fail "The copy didn't finish. Try again."
fi
LIVE_COUNTS=$(live_psql_look_only -At -c "$COUNT_ALL") || fail "Couldn't count the live data. Try again."
echo "Copied."

step 3 "Prove that the copy works"
echo "Loading it into a temporary database, which disappears afterward..."
docker run -d --rm --network none --name "$CHECK" -e POSTGRES_PASSWORD=test postgres:16 > /dev/null \
  || fail "Couldn't start the temporary database."
for _ in {1..60}; do
  docker exec "$CHECK" pg_isready -q -h 127.0.0.1 -U postgres && break
  sleep 1
done
check_psql -q --single-transaction -v ON_ERROR_STOP=1 < "$UNFINISHED" > /dev/null \
  || fail "The copy didn't load, so it can't be trusted. Try again."
COPY_COUNTS=$(check_psql -At -c "$COUNT_ALL" < /dev/null) || fail "Couldn't count what's in the copy. Try again."
if [ "$LIVE_COUNTS" != "$COPY_COUNTS" ]; then
  fail "The copy and the live site don't have the same number of rows. Someone may have been adding something just then. Try again in a minute."
fi
mv "$UNFINISHED" "$BACKUP" || fail "Couldn't give the file its final name."

echo "It works, and every table matches the live site:"
echo
echo "$COPY_COUNTS" | grep -E '^(meal|recipe|menu_entry): ' | sed 's/^/  /'
echo
echo "DONE. Saved $BACKUP ($(wc -c < "$BACKUP" | tr -d ' ') bytes)"
echo
echo "Now copy that file somewhere private outside the project. It holds your login details,"
echo "so never email it or put it anywhere public."
