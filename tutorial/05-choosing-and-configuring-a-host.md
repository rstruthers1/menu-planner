« [Back to course overview](README.md)

# Section 5: Choosing & Configuring a Host

**Time:** ~45 min · **Prerequisite:** Sections 1–4 (the app builds and runs from your `Dockerfile`, and secrets are kept out of the code)

> **Not sure about the cost?** [Section 5b](05b-five-dollar-setup.md) starts with a table comparing setups at $5, $20, $22 (AWS) and $27. Read that first, then do this section *or* 5b.
>
> **Want to try it for a month first?** [Section 5c](05c-digitalocean-one-month-trial.md) is the $20 setup from start to finish, including how to bring your data home and stop paying.

## Lecture 5.1 — Why DigitalOcean App Platform (recap of the decision, not a re-debate)

You already chose this over Render, so this lecture is about *executing* the decision well, not re-opening it. For context on why it's a reasonable fit: App Platform builds directly from a GitHub repo, using the `Dockerfile` you wrote in Section 3, and offers managed Postgres in the same dashboard. Rough cost: ~$12/mo for the app service (basic tier) + ~$15/mo for managed Postgres (the smallest tier). That's the number to budget for, not a surprise later.

## Lecture 5.2 — Managed Postgres vs. your Docker Compose Postgres

Locally, `docker-compose.yml` gives you a disposable Postgres container. In production, "disposable" is the opposite of what you want — DigitalOcean's **managed** Postgres handles automated backups, patching, and failover for you, for the price of the add-on. You will *not* reuse your local `docker-compose.yml` in production; it's dev tooling only.

### 🎯 Try it yourself (can be done before writing any code changes)

1. In the DigitalOcean dashboard, create a new **managed** Postgres database cluster. The smallest size is fine. Don't pick a "dev database": it costs less, but it has **no backups**. Choose Postgres version **16**, the same as your local one, so your backup commands work with both.
2. Note the connection details it gives you: host, port, database name, username, password, and — important — whether it requires SSL (managed Postgres almost always does). You'll need `?sslmode=require` appended to the JDBC URL if so.
3. Don't connect anything to it yet — just confirm it provisions successfully and you can see the connection string in the dashboard.

> **Give the app its own database and user** instead of `defaultdb` and `doadmin`. [Lecture 5c.3](05c-digitalocean-one-month-trial.md) has the steps. Do that before you copy your data.

## Lecture 5.3 — Copying your data to the live database

Do this **before** the app runs there for the first time, while the live database is still empty. Your local database is only read.

### 🎯 Try it yourself

Use one **Git Bash** window for all of this, from the project folder, with your local database running.

1. In DigitalOcean, add your computer's IP address to the live database's **Trusted Sources**. Then copy its **connection string**, which starts with `postgresql://`.

2. Run this, paste the connection string, and press Enter. Nothing shows as you paste, because it contains the password:

```bash
read -rs LIVE_DB && export LIVE_DB
```

3. Check that the live database is empty. (If this can't connect, check Trusted Sources again.)

```bash
docker exec -e LIVE_DB menu-planner-backend-postgres-1 sh -c 'psql "$LIVE_DB" -c "\dt"'
```

   It should say `Did not find any relations`. **If it lists tables, stop** and sort that out first.

4. Make a copy of your data that's ready to move:

```bash
docker exec menu-planner-backend-postgres-1 pg_dump -U menu_user --no-owner --no-acl menu_planner > backup/for-live-site.sql
```

5. Load it into the live database:

```bash
docker exec -i -e LIVE_DB menu-planner-backend-postgres-1 sh -c 'psql "$LIVE_DB" -q --single-transaction -v ON_ERROR_STOP=1' < backup/for-live-site.sql && echo "All copied"
```

   You'll see several small `setval` tables go by, which is normal. The copy is all or nothing: if anything goes wrong, the live database stays empty and you can try again.

### ✅ Checkpoint

It ends with `All copied`. Now count what's in each database:

```bash
COUNT='select (select count(*) from meal) meals, (select count(*) from recipe) recipes, (select count(*) from menu_entry) menu_entries'
docker exec menu-planner-backend-postgres-1 psql -U menu_user -d menu_planner -c "$COUNT"
docker exec -e LIVE_DB -e COUNT="$COUNT" menu-planner-backend-postgres-1 sh -c 'psql "$LIVE_DB" -c "$COUNT"'
```

The two sets of numbers match.

## Lecture 5.4 — Setting up both accounts without ever committing a password hash

Your accounts came along with your data, including your *old* password. Replace it before the app goes live.

### 🎯 Try it yourself

1. Make a hash for each password with the tool from Lecture 4.5. In IntelliJ, open `MakePasswordHash` and click the green arrow beside `main`. It checks the password rules, and nothing is saved. Joe can type his own in, so you never need to know it. Copy each hash, then close the Run tab, because the password shows there.

   Save both passwords in a password manager now, before you forget them.

2. Connect to the live database, in the same Git Bash window as Lecture 5.3. (In a new window, do step 2 of that lecture again first.)

```bash
docker exec -it -e LIVE_DB menu-planner-backend-postgres-1 sh -c 'psql "$LIVE_DB"'
```

   If it says `the input device is not a TTY`, put `winpty` and a space in front.

3. List the accounts:

```sql
SELECT id, name, email, admin FROM app_user ORDER BY id;
```

   You should see three rows: your real account, which has your email, and two placeholders named Rachel and Joe with no email. A row with no email can't log in, so the extra Rachel is harmless. Leave it there.

4. Set your new password, using the `id` of **your real account**:

```sql
UPDATE app_user SET password_hash = '<your-bcrypt-hash>' WHERE id = <your-id>;
```

5. Turn Joe's placeholder into his account, using the `id` of the **Joe** row. Type his email exactly as he'll type it to log in, because capital letters count:

```sql
UPDATE app_user SET email = 'joes-email@example.com', password_hash = '<joes-bcrypt-hash>' WHERE id = <joes-id>;
```

   Each one should answer `UPDATE 1`. Don't turn sign-up on for Joe, not even briefly. While it's on, anyone could use it.

### ✅ Checkpoint

```sql
SELECT name, email FROM app_user WHERE email IS NOT NULL;
```

This lists exactly two people, you and Joe. Type `\q` to leave. You'll both log in at the end of the next lecture. No password or hash has touched a file in git.

## Lecture 5.5 — Creating the App Platform service

### 🎯 Try it yourself

1. In DigitalOcean, create a new App, connect your GitHub account, and select this repo's `main` branch.
2. App Platform should find your `Dockerfile` by itself. (It has to be pushed to GitHub first.) If it lists more than one way to build the app, keep the **Dockerfile** one and remove the others. Leave the build and run commands empty, because the `Dockerfile` already has them. Check that the HTTP port is **8080**, and choose a size: **1 GB of memory** has plenty of room, or **512 MB** costs less and can be made bigger later.
3. **Before the first deploy attempt**, set these environment variables in the App Platform dashboard (App → Settings → Environment Variables) — this is where the real secret values from Sections 1 and 4 finally get used, not before:

   | Variable | Value |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `JWT_SECRET` | the value you generated in Section 1.3 |
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<db-host>:<port>/<db-name>?sslmode=require` from 5.2 |
   | `SPRING_DATASOURCE_USERNAME` | from 5.2 |
   | `SPRING_DATASOURCE_PASSWORD` | from 5.2 (mark this one "encrypted"/"secret" in the DO UI if it offers that toggle) |
   | `ANTHROPIC_API_KEY` | your real key |
   | `JINA_API_KEY` | your real key |
   | `ALLOW_REGISTRATION` | leave unset (defaults to `false`) — or set explicitly to `false` for clarity |

4. Add this app to the live database's **Trusted Sources**, and keep your own computer on the list. Once that list has anything on it, everything else is blocked, including your app. If you can't pick the app until it has been deployed once, let the first deploy fail, add it, and deploy again.
5. Deploy. Watch the build logs. They show the same steps you saw from `docker build` in Lecture 3.6, so expect a few minutes. If the build fails, read the last error in the log. If the build works but the app doesn't start, look at the runtime logs instead, and check the variables in step 3 for typos first.

### ✅ Checkpoint

The deploy finishes and DigitalOcean gives you a `*.ondigitalocean.app` URL. Loading it shows the login screen. Log in with your email and the new password from Lecture 5.4, and check that your meals and recipes are there. Then have Joe try his.

---

**Next:** [Section 6 — Deploy Day Checklist →](06-deploy-day-checklist.md)
