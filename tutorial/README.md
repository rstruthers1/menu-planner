# Shipping Menu Planner: Getting Ready to Deploy

A self-paced course on taking this app from "runs on my machine" to "live on the internet." Every lecture uses **this
repository** as the running example — real file paths, real gaps, real fixes — not generic advice.

## Who this is for

You, Rachel — comfortable full-stack, but this is your first time taking one of your own apps live. No prior deployment
experience assumed.

## What you'll learn

- Why `application.yaml` as it exists today would leak a forgeable JWT secret if deployed as-is, and how to fix it
- How to stop three different things from silently seeding or altering your database on every startup
- How to package a React frontend and a Spring Boot backend as one deployable unit
- How to make sure only you and Joe can log in: no sign-up, limited password tries, and strong passwords
- How to get back in if one of you forgets a password
- How to actually configure DigitalOcean App Platform, step by step
- What to check in the first hour after your first deploy, and on an ongoing basis after that

## How this course is organized

Like a video course, but text: each file below is a "section" containing a few short "lectures." Each lecture ends with
a **Try it yourself** (a real, scoped task in this repo) and a **Checkpoint** (how to know you got it right). Do them in
order — later sections assume earlier ones are done.

| # | Section                                                                       | Time                       | Status      |
|---|-------------------------------------------------------------------------------|----------------------------|-------------|
| 1 | [Configuration & Secrets](01-configuration-and-secrets.md)                    | ~25 min                    | Done        |
| 2 | [Database & Migrations](02-database-and-migrations.md)                        | ~20 min                    | Done        |
| 3 | [Packaging Frontend + Backend Together](03-packaging-frontend-and-backend.md) | ~30 min                    | Done        |
| 4 | [Security Hardening](04-security-hardening.md)                                | ~60 min, in short lectures | Done        |
| 5 | [Choosing & Configuring a Host](05-choosing-and-configuring-a-host.md)        | ~45 min                    | Not started |
| 5b| [The $5 Setup](05b-five-dollar-setup.md): instead of 5, with a cost comparison| ~45 min                    | Not started |
| 5c| [Try It Live for a Month](05c-digitalocean-one-month-trial.md): instead of 5 or 5b, $20 on DigitalOcean| 6 short sittings | Not started |
| 6 | [Deploy Day Checklist](06-deploy-day-checklist.md)                            | ~10 min                    | Not started |
| 7 | [Post-Deploy: First Hour & Ongoing](07-post-deploy-and-ongoing.md)            | ~35 min                    | Not started |

Update the Status column yourself as you go — this file is yours to mark up.

## The decisions already locked in

You made these calls in an earlier session; the course builds toward them rather than re-litigating them:

- **Host:** DigitalOcean App Platform — one service (Spring Boot serves the React build directly; no separate frontend
  host, no CORS to configure)
- **Schema management:** Liquibase, raw SQL changelogs (already set up — Section 2 covers what's left)
- **Your data:** copied from a local backup straight into the live database, so it never goes on GitHub
- **Backups:** automatic every day on DigitalOcean, plus your own copy once a month
- **Accounts:** just you and Joe. You set both passwords directly in the live database on first deploy, so no real
  password hash ever touches the public GitHub repo
- **Sign-up:** turned off on the server and hidden on the login screen, until the household-invite flow exists
- **Passwords:** at least 8 characters, with 5 login tries every 15 minutes
- **Forgotten passwords:** reset through the database (Lecture 7.5), with no public "forgot password" page

## Where this course leaves off

This course gets the app **deployable and safe to expose**. It does not cover: CDN/caching,
autoscaling, or CI/CD pipelines — those are real topics, just not blockers for a first deploy, so they're out of scope
here.

Start with [Section 1: Configuration & Secrets →](01-configuration-and-secrets.md)
