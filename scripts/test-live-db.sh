#!/usr/bin/env bash
# Tests the connection to the live database. It only looks: nothing is copied or changed.
#
# Run it in Git Bash, from the project folder, with your local database running:
#   bash scripts/test-live-db.sh
#
# The answers come from Connection Details in DigitalOcean (Public network, Connection parameters).
# Nothing you type is saved, and the password is never shown.

CONTAINER="menu-planner-backend-postgres-1"   # used only because it has the psql program in it

# ask "Question" "default": puts the answer, without stray spaces, in $REPLY
ask() {
  local hint=""
  [ -n "$2" ] && hint=" [$2]"
  read -rp "$1$hint: " REPLY
  REPLY="${REPLY//[[:space:]]/}"
  REPLY="${REPLY:-$2}"
}

if [ "$(docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null)" != "true" ]; then
  echo "Your local database isn't running. Start Docker Desktop and the database, then try again."
  exit 1
fi

echo "Press Enter to accept the answer in [brackets]."
echo
ask "Host" "";               PGHOST="$REPLY"
ask "Port" "25060";          PGPORT="$REPLY"
ask "Database" "defaultdb";  PGDATABASE="$REPLY"
ask "Username" "doadmin";    PGUSER="$REPLY"
read -rsp "Password (nothing will show): " PGPASSWORD
echo
PGPASSWORD="${PGPASSWORD//[[:space:]]/}"

if [ -z "$PGHOST" ] || [ -z "$PGPASSWORD" ]; then
  echo "The host and password can't be empty. Nothing was tested."
  exit 1
fi
if [[ "$PGHOST" == *://* || "$PGHOST" == *@* ]]; then
  echo "That looks like the whole connection string. For Host, use only the part that ends in .com."
  exit 1
fi

PGSSLMODE=require                                  # never connect without encryption
PGCONNECT_TIMEOUT=15                               # give up after 15 seconds
PGOPTIONS="-c default_transaction_read_only=on"    # the database refuses any changes
MSYS2_ENV_CONV_EXCL="PG"                           # stop Git Bash from altering these values
export PGHOST PGPORT PGDATABASE PGUSER PGPASSWORD PGSSLMODE PGCONNECT_TIMEOUT PGOPTIONS MSYS2_ENV_CONV_EXCL

QUERY="select current_database(),
  current_setting('server_version'),
  (select ssl from pg_stat_ssl where pid = pg_backend_pid()),
  (select count(*) from information_schema.tables where table_schema = 'public')"

echo
echo "Connecting..."
if RESULT=$(docker exec -e PGHOST -e PGPORT -e PGDATABASE -e PGUSER -e PGPASSWORD \
    -e PGSSLMODE -e PGCONNECT_TIMEOUT -e PGOPTIONS \
    "$CONTAINER" psql -X -At -F '|' -c "$QUERY" 2>&1); then
  IFS='|' read -r DB VERSION ENCRYPTED TABLES <<< "$RESULT"
  [ "$ENCRYPTED" = "t" ] && ENCRYPTED="yes" || ENCRYPTED="NO"
  echo
  echo "IT WORKED"
  echo "  Database:  $DB"
  echo "  Version:   $VERSION"
  echo "  Encrypted: $ENCRYPTED"
  echo "  Tables:    $TABLES"
  echo
  [[ "$VERSION" == 16* ]] || echo "Stop: the version should start with 16, to match your local database."
  if [ "$TABLES" = "0" ]; then
    echo "It's empty, so it's ready for your data."
  else
    echo "It already has tables. That's normal after you've copied your data, but not before."
  fi
  exit 0
fi

echo
echo "IT DIDN'T CONNECT. Nothing was changed."
echo
echo "$RESULT"
echo
case "$RESULT" in
  *"password authentication failed"*) echo "Try: copy the username and password again, using the copy button." ;;
  *"could not translate host name"*)  echo "Try: check the host for typos, and choose Public network, not VPC network." ;;
  *"timeout expired"*|*"timed out"*)  echo "Try: add your current address under Trusted Sources. To see it: curl.exe -4 https://api.ipify.org" ;;
  *"Connection refused"*)             echo "Try: check the port number." ;;
  *"does not exist"*)                 echo "Try: check the database name." ;;
  *)                                  echo "Try: check all five answers against Connection Details." ;;
esac
exit 1
