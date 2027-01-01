#!/usr/bin/env bash
# Tests the connection to the live database. It only looks: nothing is copied or changed.
#
# Run it in Git Bash, from the project folder, with your local database running:
#   bash scripts/test-live-db.sh

cd "$(dirname "$0")/.." || exit 1
source scripts/live-db-common.sh

check_local_is_running
ask_for_live_details
test_live_connection

if [ "$TABLES" = "0" ]; then
  echo "It's empty, so it's ready for your data."
else
  echo "It already has tables. That's normal after you've copied your data, but not before."
fi
