« [Back to course overview](README.md)

# Section 5: Choosing & Configuring a Host

**Time:** ~25 min · **Prerequisite:** Sections 1–4 (the app should build as one JAR with the frontend baked in, and secrets should be externalized)

## Lecture 5.1 — Why DigitalOcean App Platform (recap of the decision, not a re-debate)

You already chose this over Render, so this lecture is about *executing* the decision well, not re-opening it. For context on why it's a reasonable fit: App Platform builds directly from a GitHub repo (detects a Maven project automatically via buildpacks — this is part of why pinning `java.version` in Section 3 matters), runs it as a container without you writing a Dockerfile, and offers a managed Postgres add-on in the same dashboard. Rough cost: ~$12/mo for the app service (basic tier) + ~$15/mo for managed Postgres (the smallest tier). That's the number to budget for, not a surprise later.

## Lecture 5.2 — Managed Postgres vs. your Docker Compose Postgres

Locally, `docker-compose.yml` gives you a disposable Postgres container. In production, "disposable" is the opposite of what you want — DigitalOcean's **managed** Postgres handles automated backups, patching, and failover for you, for the price of the add-on. You will *not* reuse your local `docker-compose.yml` in production; it's dev tooling only.

### 🎯 Try it yourself (can be done before writing any code changes)

1. In the DigitalOcean dashboard, create a new Postgres database cluster (smallest/dev tier is fine to start).
2. Note the connection details it gives you: host, port, database name, username, password, and — important — whether it requires SSL (managed Postgres almost always does). You'll need `?sslmode=require` appended to the JDBC URL if so.
3. Don't connect anything to it yet — just confirm it provisions successfully and you can see the connection string in the dashboard.

## Lecture 5.3 — Creating the App Platform service

### 🎯 Try it yourself

1. In DigitalOcean, create a new App, connect your GitHub account, and select this repo's `main` branch.
2. App Platform should detect it as a Java/Maven app automatically (this is the payoff of Section 3's Java version pin and working `mvn package`). If it offers a build command, it should be `mvn clean package` (or whatever your CI equivalent is); run command should be `java -jar target/menu-planner-*.jar` — check the exact JAR name App Platform's build actually produces once it runs.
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

4. Deploy. Watch the build logs — this is the first time your `frontend-maven-plugin` setup from Section 3 runs somewhere other than your own machine, so a Node-related build failure here (rather than locally) is plausible and not a sign you did something fundamentally wrong — just something to debug against the build log's specific error.

### ✅ Checkpoint

The deploy finishes and DigitalOcean gives you a `*.ondigitalocean.app` URL. Loading it shows the login screen. Don't try to log in yet — neither of you has a password in the production database until Lecture 5.4.

## Lecture 5.4 — Setting up both accounts without ever committing a password hash

This is the step that makes "no real BCrypt hash in the public repo" actually true, not just a policy on paper.

### 🎯 Try it yourself

1. Make a hash for each password with the tool from Lecture 4.5. In IntelliJ, open `MakePasswordHash` and click the green arrow beside `main`. It checks the password rules, and nothing is saved. Joe can type his own in, so you never need to know it. Copy each hash, then close the Run tab, because the password shows there.

   Save both passwords in a password manager now, before you forget them.
2. Connect to the production database directly (DigitalOcean's dashboard gives you a connection string usable with `psql`). When the app first started, `HouseholdSeeder` created your household and an empty row for each of you. Check that they're there:
   ```sql
   SELECT u.id, u.name, u.email, h.name AS household
   FROM app_user u JOIN household h ON h.id = u.household_id;
   ```
   You should see exactly two rows, Rachel and Joe, both in Struthers, with no email yet. If you see anything else, stop and sort that out first.
3. Fill in both rows. Use each email exactly as you'll type it when you log in, because capital letters count:
   ```sql
   UPDATE app_user SET email = 'your-email@example.com', password_hash = '<your-bcrypt-hash>', admin = true
   WHERE name = 'Rachel';
   UPDATE app_user SET email = 'joes-email@example.com', password_hash = '<joes-bcrypt-hash>'
   WHERE name = 'Joe';
   ```
   Each one should answer `UPDATE 1`. Don't `INSERT` a new household or new users here. A second "Struthers" household would stop the app from starting.

   Don't turn sign-up on for Joe, not even briefly. While it's on, anyone could use it.
4. Log in through the real production URL with your email and password, then have Joe try his.

### ✅ Checkpoint

You can both log in to the production app, there are no other accounts in the database, and at no point did a real password or hash touch a file that got committed to git.

---

**Next:** [Section 6 — Deploy Day Checklist →](06-deploy-day-checklist.md)
