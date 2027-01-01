« [Back to course overview](README.md)

# Section 7: Post-Deploy — First Hour & Ongoing

**Time:** ~35 min · **Prerequisite:** you've actually deployed

## Lecture 7.1 — The first-hour smoke test

Right after deploy, before you tell Joe it's ready, walk through the app exactly as a real user would — this catches the class of bug that only shows up in production configuration, not in code:

- [ ] Log in with the account you set up in Lecture 5.4
- [ ] Log out and confirm the login screen has no sign-up option
- [ ] Load the week planner — does weather data show up? (This confirms the Open-Meteo outbound call works from DigitalOcean's network, not just your home network.)
- [ ] Add a meal, add a recipe with ingredients, confirm it saves and reloads correctly
- [ ] Trigger an AI suggestion — confirms `ANTHROPIC_API_KEY` actually made it into the running container correctly, not just into the DO dashboard
- [ ] Try `POST /api/auth/register` (via curl or your browser's dev tools network tab replaying a request) and confirm it's actually rejected in the live environment, not just in your local test

## Lecture 7.2 — Where to actually look when something's wrong

DigitalOcean App Platform's "Runtime Logs" tab is your `mvn spring-boot:run` console output, just remote. If the app fails to start, that's the first place to check — most first-deploy failures are a missing/misnamed environment variable (Spring logging exactly which property it couldn't resolve is one of the more genuinely helpful error messages Spring Boot produces).

If a request 500s in the running app, check that logs are actually at a level that shows the error — this is exactly why Section 1's `application-prod.yaml` sets `com.menuplanner.controller` to `WARN` rather than something that hides real errors. `WARN` still surfaces exceptions; it just drops the routine per-request debug noise.

## Lecture 7.3 — Rotating a secret, when (not if) you need to

At some point you'll want to change `JWT_SECRET` or an API key. The mechanics: update the value in DigitalOcean's environment variables, redeploy. One consequence worth knowing in advance so it doesn't look like a bug: rotating `JWT_SECRET` invalidates every currently-issued login token immediately — everyone (you, Joe) gets logged out and has to log in again. That's expected, not a sign something broke.

## Lecture 7.4 — What "ongoing" actually means for a household app this size

You don't need a monitoring dashboard or on-call rotation for an app two people use. What's actually worth doing periodically:

- Glance at two billing pages occasionally: DigitalOcean's for hosting, and the Claude Console's for Claude. Claude usage is billed by Anthropic, so a runaway cost (like a retry loop that keeps calling Claude) shows up there, **not** on DigitalOcean's page
- Once a month, check that DigitalOcean's automatic backups are still running and save your own copy (Lecture 7.6)
- When you eventually build the household-invite flow, that's the natural time to flip `ALLOW_REGISTRATION` handling from "env flag, mostly off" to something more permanent — worth a note in your project backlog now so it doesn't get forgotten once the app just works

## Lecture 7.5 — Break glass: resetting a forgotten password

If you or Joe forget a password, you can always get back in, as long as you can get into your **DigitalOcean account**. There's no "forgot password" page on purpose: it would be one more thing for a stranger to attack.

### 🚨 The steps

1. **Got "Too many tries"?** Wait 15 minutes, or restart the app from DigitalOcean. You may not need a reset at all.
2. **Make a new hash.** In IntelliJ, open `MakePasswordHash`, click the green arrow beside `main`, and type the new password. Save it in your password manager, then copy the hash.
3. **Connect to the live database**, the same way as in Lecture 5.4 (start with step 2 of Lecture 5.3). If it won't connect, check that your computer is allowed under the database's **Trusted Sources** in DigitalOcean. Your home internet address can change, and `curl.exe -4 https://api.ipify.org` shows the current one.
4. **Find the account**, in case you've forgotten the email too:

```sql
SELECT name, email FROM app_user ORDER BY name;
```

5. **Set the new password:**

```sql
UPDATE app_user SET password_hash = '<the-new-hash>' WHERE email = '<the-email>';
```

   It should answer `UPDATE 1`. If it says `UPDATE 0`, the email doesn't match exactly, and nothing changed.

6. **Log in** with the new password.

**If you think someone else knew the old password**, also change `JWT_SECRET` (Lecture 7.3). A login lasts 30 days, so changing the password alone doesn't log anyone out.

### 🎯 Try it yourself

Practice on your own computer before you go live, so it isn't new to you when you're locked out. Do steps 2 to 6, but connect to your local database for step 3:

```powershell
docker compose exec postgres psql -U menu_user -d menu_planner
```

This changes the password you use on your own computer, so save the new one. Type `\q` to leave the database.

### ✅ Checkpoint

You logged in on your own computer with the new password.

### Keep the spare key safe

The one thing that could really lock you out is losing your DigitalOcean account, so:

- [ ] Turn on two-factor login for DigitalOcean, and save its recovery codes somewhere other than your phone. **If you log in with Google or GitHub, do this in that account instead**, because that account is now the key to DigitalOcean
- [ ] Protect the email address on that account the same way, because it can reset everything else
- [ ] Make sure Joe knows where these steps and the recovery codes are

## Lecture 7.6 — Backups: check them, and keep your own copy

DigitalOcean backs up the live database every day by itself. Do this lecture once in the first week, then once a month. A repeating calendar reminder helps.

### 🎯 Try it yourself

1. In DigitalOcean, open the live database and look at its backups. There should be one from the last day or so.

2. Save your own copy. In **Git Bash**, from the project folder, with your local database running, do step 2 of Lecture 5.3 (paste the connection string). Then:

```bash
LIVE_COPY="backup/live_backup_$(date +%Y-%m-%d_%H%M).sql"
docker exec -e LIVE_DB menu-planner-backend-postgres-1 sh -c 'pg_dump "$LIVE_DB" --no-owner --no-acl' > "$LIVE_COPY" && echo "Saved $LIVE_COPY"
```

3. Prove that it works, by loading it into a temporary database that disappears afterward:

```bash
docker run -d --rm --name backup-test -e POSTGRES_PASSWORD=test postgres:16
sleep 10
docker exec -i backup-test psql -U postgres -q --single-transaction -v ON_ERROR_STOP=1 < "$LIVE_COPY" > /dev/null && echo "Backup works"
docker exec backup-test psql -U postgres -c 'select (select count(*) from meal) meals, (select count(*) from recipe) recipes, (select count(*) from menu_entry) menu_entries'
docker stop backup-test
```

4. Copy the file somewhere private outside the project. It holds your login details, so not anywhere public.

### ✅ Checkpoint

You saw `Saved` and `Backup works`, and the counts look right for your live site.

### 🚨 If you ever need to restore

1. **Don't delete anything.** The damaged database can still be useful.
2. In DigitalOcean, open the database and restore from a backup, choosing a time just before the problem. This makes a **new** database and leaves the old one alone.
3. Add the app and your computer to the new database's **Trusted Sources**.
4. In the app's settings, change the three `SPRING_DATASOURCE_...` values to the new database's, then redeploy.
5. Log in and check your data. Delete the old database only when you're sure, because you pay for both until then.

If the automatic backups can't help, make a new, empty managed database and load your newest monthly copy into it, the same way as Lecture 5.3.

## Course complete

You've taken the app from "runs on my machine, secrets in a public repo, schema managed by three different things" to "one deployable JAR, secrets externalized, registration locked down, running on a real host with a real database." That's the actual bar for "ready to deploy" — not perfect, not finished, but safe to expose and honest about what's still deferred.

The deferred-but-real topics — custom domain, CI/CD, monitoring — are legitimate next courses, not gaps in this one. Note them in your backlog rather than scope-creeping this deploy.

« [Back to course overview](README.md)
