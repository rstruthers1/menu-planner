# Shared by the other scripts in this folder. Don't run this one by itself.

LOCAL="menu-planner-backend-postgres-1"   # your local database, which also has the psql program in it

# One line per table, with the number of rows in it
COUNT_ALL="select tablename || ': ' ||
  (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from public.%I', tablename), false, true, '')))[1]::text
  from pg_tables where schemaname = 'public' order by tablename"

# ask "Question" "default": puts the answer, without stray spaces, in $REPLY
ask() {
  local hint=""
  [ -n "$2" ] && hint=" [$2]"
  read -rp "$1$hint: " REPLY
  REPLY="${REPLY//[[:space:]]/}"
  REPLY="${REPLY:-$2}"
}

check_local_is_running() {
  if [ "$(docker inspect -f '{{.State.Running}}' "$LOCAL" 2>/dev/null)" != "true" ]; then
    echo "Your local database isn't running. Start Docker Desktop and the database, then try again."
    exit 1
  fi
}

# ask_for_live_details "database" "user": asks for the live database's details, suggesting those two.
# Nothing is saved, and the password is never shown.
ask_for_live_details() {
  echo "Find these in DigitalOcean: Connection Details, Public network, Connection parameters."
  echo "Paste with right-click or Shift+Insert. Press Enter to accept an answer in [brackets]."
  echo
  ask "Host" "";               PGHOST="$REPLY"
  ask "Port" "25060";          PGPORT="$REPLY"
  ask "Database" "$1";         PGDATABASE="$REPLY"
  ask "Username" "$2";         PGUSER="$REPLY"
  read -rsp "Password (nothing will show): " PGPASSWORD
  echo
  PGPASSWORD="${PGPASSWORD//[[:space:]]/}"

  if [ -z "$PGHOST" ] || [ -z "$PGPASSWORD" ]; then
    echo "The host and password can't be empty. Nothing was done."
    exit 1
  fi
  if [[ "$PGHOST" == *://* || "$PGHOST" == *@* ]]; then
    echo "That looks like the whole connection string. For Host, use only the part that ends in .com."
    exit 1
  fi

  PGSSLMODE=require           # never connect without encryption
  PGCONNECT_TIMEOUT=15        # give up after 15 seconds
  MSYS2_ENV_CONV_EXCL="PG"    # stop Git Bash from altering these values
  export PGHOST PGPORT PGDATABASE PGUSER PGPASSWORD PGSSLMODE PGCONNECT_TIMEOUT PGOPTIONS MSYS2_ENV_CONV_EXCL
}

# Runs psql on the live database
live_psql() {
  docker exec -i -e PGHOST -e PGPORT -e PGDATABASE -e PGUSER -e PGPASSWORD \
    -e PGSSLMODE -e PGCONNECT_TIMEOUT -e PGOPTIONS "$LOCAL" psql -X "$@"
}

# The same, but the live database refuses any changes
live_psql_look_only() {
  PGOPTIONS="-c default_transaction_read_only=on" live_psql "$@" < /dev/null
}

# Connects and shows what it found. Puts the number of tables in $TABLES, and t in $CAN_CREATE if
# this user is allowed to create tables. Stops if it can't connect.
test_live_connection() {
  local query result db version encrypted user
  query="select current_database(),
    current_setting('server_version'),
    (select ssl from pg_stat_ssl where pid = pg_backend_pid()),
    (select count(*) from pg_tables where schemaname = 'public'),
    current_user,
    has_schema_privilege('public', 'create')"
  echo
  echo "Connecting..."
  if ! result=$(live_psql_look_only -At -F '|' -c "$query" 2>&1); then
    echo
    echo "IT DIDN'T CONNECT. Nothing was changed."
    echo
    echo "$result"
    echo
    case "$result" in
      *"password authentication failed"*) echo "Try: copy the username and password again, using the copy button." ;;
      *"could not translate host name"*)  echo "Try: check the host for typos, and choose Public network, not VPC network." ;;
      *"timeout expired"*|*"timed out"*)  echo "Try: add your current address under Trusted Sources. To see it: curl.exe -4 https://api.ipify.org" ;;
      *"Connection refused"*)             echo "Try: check the port number." ;;
      *"does not exist"*)                 echo "Try: check the database name." ;;
      *)                                  echo "Try: check all five answers against Connection Details." ;;
    esac
    exit 1
  fi
  IFS='|' read -r db version encrypted TABLES user CAN_CREATE <<< "$result"
  [ "$encrypted" = "t" ] && encrypted="yes" || encrypted="NO"
  echo
  echo "IT WORKED"
  echo "  Database:  $db"
  echo "  User:      $user"
  echo "  Version:   $version"
  echo "  Encrypted: $encrypted"
  echo "  Tables:    $TABLES"
  echo
  if [[ "$version" != 16* ]]; then
    echo "Stop: the version should start with 16, to match your local database."
    exit 1
  fi
}
