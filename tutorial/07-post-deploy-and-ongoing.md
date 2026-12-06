« [Back to course overview](README.md)

# Section 7: Post-Deploy — First Hour & Ongoing

**Time:** ~10 min · **Prerequisite:** you've actually deployed

## Lecture 7.1 — The first-hour smoke test

Right after deploy, before you tell Joe it's ready, walk through the app exactly as a real user would — this catches the class of bug that only shows up in production configuration, not in code:

- [ ] Log in with the account you created in Lecture 5.4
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

- Glance at DigitalOcean's billing page occasionally — a runaway Anthropic API cost (e.g., an infinite retry loop calling Claude) would show up there before anywhere else
- Confirm the managed Postgres backup settings still match what you decided in Section 2 — DigitalOcean's dashboard shows retention window and last backup timestamp
- When you eventually build the household-invite flow, that's the natural time to flip `ALLOW_REGISTRATION` handling from "env flag, mostly off" to something more permanent — worth a note in your project backlog now so it doesn't get forgotten once the app just works

## Course complete

You've taken the app from "runs on my machine, secrets in a public repo, schema managed by three different things" to "one deployable JAR, secrets externalized, registration locked down, running on a real host with a real database." That's the actual bar for "ready to deploy" — not perfect, not finished, but safe to expose and honest about what's still deferred.

The deferred-but-real topics — custom domain, CI/CD, automated backups beyond the platform default, monitoring — are legitimate next courses, not gaps in this one. Note them in your backlog rather than scope-creeping this deploy.

« [Back to course overview](README.md)
