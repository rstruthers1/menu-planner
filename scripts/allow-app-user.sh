#!/usr/bin/env bash
# Lets the app's own user create tables in the app's own database. Run it once, before copying data.
# This is the only script here that uses doadmin, the user that's in charge of the whole server.
#
# First, in DigitalOcean, add a database named menu_planner and a user named menu_app.
# Then run this in Git Bash, from the project folder, with your local database running:
#   bash scripts/allow-app-user.sh

cd "$(dirname "$0")/.." || exit 1
source scripts/live-db-common.sh

APP_USER="menu_app"

echo "This lets $APP_USER create tables in the live database. It doesn't touch any data."
echo "In Connection Details, choose Database: menu_planner and User: doadmin."
echo
check_local_is_running
ask_for_live_details "menu_planner" "doadmin"
if [ "$PGDATABASE" = "defaultdb" ]; then
  echo "Use the menu_planner database here, not defaultdb. Nothing was changed."
  exit 1
fi
test_live_connection

if ! live_psql -q -v ON_ERROR_STOP=1 -c "grant usage, create on schema public to $APP_USER" < /dev/null; then
  echo
  echo "That didn't work. If it says the role doesn't exist, add the user $APP_USER in DigitalOcean first."
  exit 1
fi
if [ "$(live_psql_look_only -At -c "select has_schema_privilege('$APP_USER', 'public', 'create')")" != "t" ]; then
  echo "$APP_USER still can't create tables. Stop here and ask for help with the message above."
  exit 1
fi
echo "DONE. $APP_USER can now create tables in $PGDATABASE."
echo "From here on, use $APP_USER, not doadmin."
