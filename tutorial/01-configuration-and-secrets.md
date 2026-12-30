« [Back to course overview](README.md)

# Section 1: Configuration & Secrets

**Time:** ~25 min · **Prerequisite:** none

## Lecture 1.1 — Why this is the first section, not an afterthought

Your repo is public. Anything committed to `src/main/resources/application.yaml` is on the internet the moment you push, whether or not you ever deploy. "Get ready to deploy" starts with configuration, because a secrets mistake here is the one category of mistake that can't be undone by force-pushing a fix — if a real secret ever lands in git history, it has to be treated as burned and rotated, not just removed.

The good news: you already got most of this right.

## Lecture 1.2 — What you already did correctly

Open `src/main/resources/application.yaml`. Two lines are the template to copy for everything else:

```yaml
anthropic:
  api-key: ${ANTHROPIC_API_KEY:}
jina:
  api-key: ${JINA_API_KEY:}
```

`${VAR_NAME:default}` is Spring's placeholder syntax: at startup, Spring reads the environment variable `ANTHROPIC_API_KEY` and substitutes it in. The `:` followed by nothing means "default to an empty string if the env var isn't set." **The actual key value never appears in the file, in git, or in your repo's history.** This is exactly the pattern to use for every secret.

## Lecture 1.3 — The one line that would leak in production

Same file, a few lines down:

```yaml
jwt:
  secret: ${JWT_SECRET:please-change-this-in-production-must-be-32-plus-chars!!}
```

This looks like the same safe pattern, but look closer: unlike the API keys, this one has a **real, usable fallback value** baked into the default — and that fallback is sitting in a public repo. If you deploy without explicitly setting `JWT_SECRET` in your hosting environment, your production server signs login tokens with a secret that anyone on GitHub can read. Anyone who has it can forge a valid JWT for any user — including you.

This isn't a "someday" fix. It's a one-line environment variable you must set before the first real deploy, and it's worth understanding *why* now so you don't reach for the wrong fix later — deleting the default would break local dev (nothing would set `JWT_SECRET` locally), so the fallback should stay for local convenience. The fix is entirely on the hosting side: make sure your DigitalOcean App Platform environment variables (Section 5) include a real `JWT_SECRET`, generated fresh, never reused from anywhere else.

### 🎯 Try it yourself

Generate a real secret now, so it's ready when you get to Section 5:

In Git Bash:

```bash
openssl rand -base64 48
```

Or in PowerShell, where `openssl` usually isn't available:

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

Both make the same kind of secret, so you only need one of them.

Save the output somewhere private (a password manager, not a file in this repo). You'll paste it into DigitalOcean's environment variable settings later — never into a file that gets committed.

### ✅ Checkpoint

You should be able to answer: *if `JWT_SECRET` is never set in production, what's the actual attacker capability?* (Answer: forging a valid login token for any household, without a password — because the app would sign and verify tokens with a secret anyone can read on GitHub.)

## Lecture 1.4 — Profiles: local vs. production settings

Right now there's exactly one `application.yaml`, and it's tuned for local development:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/menu_planner
    username: menu_user
    password: menu_pass
  jpa:
    show-sql: true
logging:
  level:
    com.menuplanner.controller: DEBUG
```

None of this is wrong for local dev — `menu_user`/`menu_pass` is a throwaway Docker Compose credential, not a real secret (check `docker-compose.yml` and you'll see it's the same value, which is fine for a container only reachable on your own machine). But you don't want `show-sql: true` and DEBUG-level controller logging running against your real production database — it's noisy, slightly slower, and DEBUG logs can end up echoing request data you'd rather not have in log storage.

Spring Boot's answer to "different settings per environment" is **profiles**: an `application-prod.yaml` that only applies when the `prod` profile is active, layered on top of the base `application.yaml`.

### 🎯 Try it yourself

Create `src/main/resources/application-prod.yaml`:

```yaml
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL}
    username: ${SPRING_DATASOURCE_USERNAME}
    password: ${SPRING_DATASOURCE_PASSWORD}
  jpa:
    show-sql: false

springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false

logging:
  level:
    com.menuplanner.controller: WARN
    com.menuplanner.filter: WARN
```

Notice there's no fallback default on the datasource env vars this time (no `:something` after the variable name) — if DigitalOcean fails to inject the database credentials, you want the app to fail loudly at startup, not silently try to connect to `localhost:5432` in production.

The `springdoc` lines turn off the Swagger page and the API description behind it, so the live site doesn't hand strangers a list of your API's addresses. Swagger keeps working on your own computer. This only hides the list; your login is what protects the API itself.

You'll tell Spring to use this profile via an environment variable (`SPRING_PROFILES_ACTIVE=prod`) when you configure DigitalOcean in Section 5 — nothing to wire up yet.

### ✅ Checkpoint

Run `mvn spring-boot:run` locally with no profile set. It should behave exactly as before — `application-prod.yaml` is inert until something activates the `prod` profile.

## Lecture 1.5 — Catch secrets automatically with Gitleaks

Gitleaks is a free tool that looks for passwords and keys. You'll set it up to run by itself on every commit. If it finds a secret, the commit stops, so the secret never gets into your git history.

### 🎯 Try it yourself

1. Install it. In PowerShell:

```powershell
winget install --id Gitleaks.Gitleaks --exact
```

   Then close and reopen your terminal and IntelliJ, so they can find it.

2. Check everything you've ever committed. From the project folder:

```powershell
gitleaks git --redact --verbose
```

   It should end with `no leaks found`. (`--redact` keeps any secret it finds off your screen.)

3. Make it run on every commit. In **Git Bash**, from the project folder:

```bash
printf '%s\n' '#!/bin/sh' 'gitleaks git --pre-commit --staged --redact --verbose --no-banner' > .git/hooks/pre-commit
```

   This makes a small file called a *hook*, which git runs before each commit. IntelliJ's Commit button uses it too. The `.git` folder isn't pushed to GitHub, so repeat steps 1 and 3 if you ever set the project up on another computer.

4. Test it with a made-up key. In **Git Bash**:

```bash
echo "api-key: $(openssl rand -hex 32)" > leak-test.yaml
git add leak-test.yaml
git commit -m "Test Gitleaks"
```

   The commit should stop, with `leaks found: 1`.

5. Clean up the test:

```bash
git reset leak-test.yaml
rm leak-test.yaml
```

### ✅ Checkpoint

- The test commit was stopped.
- `git status` no longer shows `leak-test.yaml`.
- Your next real commit goes through as usual.

**If a commit ever says `gitleaks: command not found`**, reopen the terminal or IntelliJ. The commit stops on purpose, because nothing was checked.

### If it stops a real commit

- **It's a real secret:** take it out of the file and use an environment variable, as in Lecture 1.3. If it was already pushed, make a new secret too. Deleting the line isn't enough, because git history remembers.
- **It's a false alarm:** copy the `Fingerprint` line's value into a file named `.gitleaksignore` in the project folder, and commit again.

### What it can miss

It finds things that *look* like secrets. When tested on this project, it missed:

- A password made of ordinary words
- A BCrypt password hash, like the ones you'll make in Lecture 5.4
- A real secret typed in as the default inside `${JWT_SECRET:...}`

So the main rule still stands: real secrets go in 1Password and DigitalOcean, never in a project file.

**Your backup:** GitHub also blocks pushes that contain many well-known kinds of keys. On GitHub, open your account's **Settings → Code security** and make sure **Push protection for yourself** is on.

---

**Next:** [Section 2 — Database & Migrations →](02-database-and-migrations.md)
