« [Back to course overview](README.md)

# Section 6: Deploy Day Checklist

**Time:** ~10 min to review · **Prerequisite:** Sections 1–5 completed

This is the single-page version of everything above — print it mentally, run through it top to bottom right before you deploy for real. Each line links back to where it was taught if you need a refresher.

## Secrets ([Section 1](01-configuration-and-secrets.md))

- [ ] Real `JWT_SECRET` generated (`openssl rand -base64 48`) and set as an env var on the host — not the default in `application.yaml`
- [ ] `gitleaks git --redact` says `no leaks found`, and Gitleaks runs on every commit
- [ ] `application-prod.yaml` exists with `show-sql: false` and non-DEBUG logging

## Database ([Section 2](02-database-and-migrations.md))

- [ ] `HouseholdSeeder.java` no longer runs any `jdbc` lines on startup
- [ ] `MenuEntryExcelLoader`, `MealMigrationRunner` and `menu_seed.xlsx` removed
- [ ] You have a backup from today, with a copy outside the project folder
- [ ] Your data is copied to the live database (Lecture 5.3), and the counts match
- [ ] You know your actual backup/recovery story for the production database (even if the honest answer today is "relying on DigitalOcean's automated backups" — know it, don't assume it)

## Build ([Section 3](03-packaging-frontend-and-backend.md))

- [ ] `mvn package` produces a JAR containing the built React app under `static/`
- [ ] Running that JAR standalone (`java -jar ...`, Postgres up) serves the real app at `/`, no Vite dev server involved
- [ ] `<java.version>` explicitly set in `pom.xml`

## Security ([Section 4](04-security-hardening.md))

- [ ] `ALLOW_REGISTRATION` flag exists and defaults to `false`; `/api/auth/register` returns 403 when unset
- [ ] The login screen has no sign-up option
- [ ] Login stops after 5 wrong passwords
- [ ] Both passwords were made with `MakePasswordHash`, so they passed the rules
- [ ] You've practiced the break-glass password reset on your own computer ([Lecture 7.5](07-post-deploy-and-ongoing.md))
- [ ] Your DigitalOcean and GitHub accounts have two-factor login, with the recovery codes saved somewhere safe
- [ ] Confirmed no `CorsConfigurationSource`/`@CrossOrigin` was added unnecessarily (single-origin deploy doesn't need it)
- [ ] Swagger disabled in production: `springdoc.api-docs.enabled: false` and `springdoc.swagger-ui.enabled: false` in `application-prod.yaml`; `/swagger-ui.html` returns 404 on the live site

## Host setup ([Section 5](05-choosing-and-configuring-a-host.md))

- [ ] DigitalOcean managed Postgres cluster provisioned
- [ ] App Platform service connected to GitHub `main`, build/run commands confirmed against actual build output
- [ ] All environment variables set in the DO dashboard *before* first deploy: `SPRING_PROFILES_ACTIVE`, `JWT_SECRET`, `SPRING_DATASOURCE_*`, `ANTHROPIC_API_KEY`, `JINA_API_KEY`
- [ ] Your account and Joe's set up directly in the production database, and no other accounts exist — no real password hash ever committed

## The one question to ask yourself before clicking deploy

*"If this goes live right now and someone finds the URL in the next five minutes, what can they do?"*

With everything above checked, the honest answer should be: they can view the login screen and nothing else — registration is closed, the JWT secret isn't public, and there's no unauthenticated data-bearing endpoint. If your answer to that question is different, that's the gap to close before Section 5, not after.

---

**Next:** [Section 7 — Post-Deploy: First Hour & Ongoing →](07-post-deploy-and-ongoing.md)
