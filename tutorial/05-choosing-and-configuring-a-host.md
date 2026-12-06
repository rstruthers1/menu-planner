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

The deploy finishes and DigitalOcean gives you a `*.ondigitalocean.app` URL. Loading it shows the login screen. Don't try to log in yet — there's no account in the production database until Lecture 5.4.

## Lecture 5.4 — Creating your account without ever committing a password hash

This is the step that makes "no real BCrypt hash in the public repo" actually true, not just a policy on paper.

### 🎯 Try it yourself

1. Generate a BCrypt hash of your real password *locally* (never send your real password to a script you haven't read):
   ```java
   // scratch code, run once, don't commit it
   System.out.println(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("your-real-password"));
   ```
2. Connect to the production database directly (DigitalOcean's dashboard gives you a connection string usable with `psql`) and insert your household and user row by hand:
   ```sql
   INSERT INTO household (name) VALUES ('Struthers');
   INSERT INTO app_user (name, email, password_hash, household_id, admin)
   VALUES ('Rachel', 'your-email@example.com', '<bcrypt-hash-from-step-1>',
           (SELECT id FROM household WHERE name = 'Struthers'), true);
   ```
   Adjust column names to match your actual `AppUser`/`Household` schema if they differ.
3. Log in through the real production URL with that email/password.

### ✅ Checkpoint

You're logged into the production app, on the production database, and at no point did a real password or hash touch a file that got committed to git.

---

**Next:** [Section 6 — Deploy Day Checklist →](06-deploy-day-checklist.md)
