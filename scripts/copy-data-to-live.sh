#!/usr/bin/env bash
# Copies your local data to a new, EMPTY live database, one step at a time.
# It pauses before each step. Your local database is only read, never changed.
#
# Run it in Git Bash, from the project folder, with your local database running:
#   bash scripts/copy-data-to-live.sh

cd "$(dirname "$0")/.." || exit 1
source scripts/live-db-common.sh

COPY="backup/for-live-site.sql"

step() {
  echo
  echo "------------------------------------------------------------"
  echo "STEP $1 of 5: $2"
  echo "------------------------------------------------------------"
}

pause() {
  echo
  read -rp "Press Enter to go on, or Ctrl+C to stop here. " || exit 1
}

local_psql() {
  docker exec "$LOCAL" psql -X -U menu_user -d menu_planner "$@"
}

# One line per table, with the number of rows in it
COUNT_ALL="select tablename || ': ' ||
  (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from public.%I', tablename), false, true, '')))[1]::text
  from pg_tables where schemaname = 'public' order by tablename"

echo "This copies the data on your computer to your live database."
echo "It pauses before each step, and nothing live changes until step 4."
echo "Please stop your local app first, so nothing changes during the copy."
check_local_is_running
pause

step 1 "Connect to the live database"
echo "This only looks."
echo
ask_for_live_details "menu_planner" "menu_app"
if [ "$PGUSER" = "doadmin" ] || [ "$PGDATABASE" = "defaultdb" ]; then
  echo
  echo "Use the app's own user and database (menu_app and menu_planner), not doadmin or defaultdb."
  echo "Whoever loads the tables owns them, so this matters. Nothing was changed."
  exit 1
fi
test_live_connection
if [ "$CAN_CREATE" != "t" ]; then
  echo "This user can't create tables yet. Run this first: bash scripts/allow-app-user.sh"
  exit 1
fi

step 2 "Make sure the live database is empty"
if [ "$TABLES" != "0" ]; then
  echo "It already has $TABLES tables, so this stops here to protect what's in it."
  echo "Nothing was changed."
  exit 1
fi
echo "It's empty. Good."
pause

step 3 "Make a copy of your LOCAL data"
echo "This reads your local database and saves a file: $COPY"
if ! docker exec "$LOCAL" pg_dump -U menu_user --no-owner --no-acl menu_planner > "$COPY" \
    || ! grep -q "PostgreSQL database dump complete" "$COPY"; then
  echo
  echo "The copy didn't finish. Nothing live was changed."
  exit 1
fi
if ! LOCAL_COUNTS=$(local_psql -At -c "$COUNT_ALL"); then
  echo "Couldn't count your local data. Nothing live was changed."
  exit 1
fi
echo
echo "Saved. Here's how many rows are in each of your local tables:"
echo
echo "$LOCAL_COUNTS" | sed 's/^/  /'

step 4 "Load that copy into the LIVE database"
echo "This is the step that changes the live database."
echo "It's all or nothing: if anything goes wrong, the live database stays empty."
echo
read -rp "Type yes to do it: " ANSWER
if [ "$ANSWER" != "yes" ]; then
  echo "Stopped. Nothing live was changed."
  exit 1
fi
echo
echo "Loading..."
trap '' INT    # don't let Ctrl+C cut this step off halfway
if ! live_psql -q --single-transaction -v ON_ERROR_STOP=1 < "$COPY" > /dev/null; then
  echo
  echo "It didn't load. The live database should still be empty. You can run this script again to check."
  exit 1
fi
trap - INT
echo "All copied."

step 5 "Check that both databases match"
if ! LIVE_COUNTS=$(live_psql_look_only -At -c "$COUNT_ALL"); then
  echo "The data was loaded, but the check couldn't connect. Don't run this script again. Ask for help with the message above."
  exit 1
fi
if [ "$LOCAL_COUNTS" != "$LIVE_COUNTS" ]; then
  echo "THEY DON'T MATCH. Don't go on yet. Here's the live database:"
  echo
  echo "$LIVE_COUNTS" | sed 's/^/  /'
  exit 1
fi
echo "Every table has the same number of rows in both places."
echo
echo "$LIVE_COUNTS" | grep -E '^(meal|recipe|menu_entry): ' | sed 's/^/  /'
echo
echo "DONE. Your data is in the live database, and your local data hasn't changed."
