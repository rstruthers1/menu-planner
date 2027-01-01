« [Back to course overview](README.md)

# Section 5b: The $5 Setup

**Time:** ~45 min · **Prerequisite:** Sections 1–4 · **Do this *or* [Section 5](05-choosing-and-configuring-a-host.md), not both**

## Compare first

Prices were checked on December 31, 2026, before any tax. Your app code is the same in all of them.

| | **$5 setup** (this page) | **$20 setup** (Section 5, small app) | **$22 setup** (AWS Lightsail, small app) | **$27 setup** (Section 5 as written) |
|---|---|---|---|---|
| **App** | DigitalOcean, 512 MB: $5 | DigitalOcean, 512 MB: $5 | AWS, 512 MB: $7 | DigitalOcean, 1 GB: $12 |
| **Database** | Neon, free plan: $0 | DigitalOcean, single node: $15 | AWS, single node: $15 | DigitalOcean, single node: $15 |
| **Cost per year** | **$60** | **$240** | **$264** | **$324** |
| **Automatic backups** | None to count on. **You make your own every week** | Every day, kept 7 days | Every day, kept 7 days | Every day, kept 7 days |
| **If data is lost** | Go back to your last weekly copy | Go back to a time you choose in the last 7 days | Same as the $20 setup | Same as the $20 setup |
| **Who can reach the database** | Anyone with the password | Only your app and your computer, and they need the password | Only your AWS services. To copy your data in, you'd open it for a while to anyone with the password | Same as the $20 setup |
| **Speed** | A short pause after a quiet spell | No pause | No pause | No pause |
| **Accounts to look after** | Two: DigitalOcean and Neon | One | One | One |
| **Putting updates online** | Push to GitHub | Push to GitHub | Build it on your computer, then send it to AWS | Push to GitHub |
| **Room to spare in the app** | Some | Some | Some | Plenty |

**The real difference is backups.** The extra $15 a month buys a database that looks after itself. With the $5 setup, that job is yours.

- **Choose $5** if you'll keep up a 5-minute weekly backup, and losing up to a week of changes would only be annoying.
- **Choose $20** if you'd rather not think about it. [Section 5c](05c-digitalocean-one-month-trial.md) has the steps, set up as a one-month trial.
- **$22 (AWS)** isn't our pick. It costs a little more than the $20 setup, gives you about the same thing, and takes more work. This course doesn't have steps for it. It makes sense if you want to learn AWS, but do that as a separate project.
- **$27** is worth it only if 512 MB turns out to be too small. You can change the app's size later.

**Before choosing AWS, know that:**

- **Its free offer runs out.** New accounts get $100 in credits, and can earn up to $100 more. A free account closes after 6 months, or sooner if the credits run out.
- **Turning the app off doesn't stop the charges.** You have to delete it.
- **Check the Postgres version first.** Its help page lists versions only up to 12, and you use 16. The page may be out of date.

**Two others we looked at, at about $12 a month each:**

- **DigitalOcean app + its "dev database" ($5 + $7): skip it.** It accepts connections only from the app, so you couldn't copy your data in or save backups from your computer the way this course does. DigitalOcean recommends its managed database for real use.
- **Heroku app + database ($7 + $5): fine to use, but not our pick.** It can make daily backups, kept 7 days. In February 2026 [Heroku said](https://www.heroku.com/blog/an-update-on-heroku/) it would focus on keeping the service stable and supported. It still takes new customers, still adds some features, and hasn't announced a closing date. Its long-term future is just less certain, and it would need its own setup steps.

**You can switch or stop.** DigitalOcean's and Neon's prices are for the time you use. Moving from $5 to $20 later means copying your data to a new database and changing three settings. If you stop, delete the app and any DigitalOcean database so the charges end. Your code and your local data stay with you.

Your Claude and Jina usage is billed separately in every setup.

Prices: [App Platform](https://docs.digitalocean.com/products/app-platform/details/pricing/) · [DigitalOcean Postgres](https://docs.digitalocean.com/products/databases/postgresql/details/pricing/) · [Neon](https://neon.com/pricing) · [Heroku](https://www.heroku.com/pricing/) · [AWS Lightsail](https://aws.amazon.com/lightsail/pricing/) · [AWS free offer](https://aws.amazon.com/free/)

---

**The rest of this page is the $5 setup.** The app has been tested in 512 MB, but not with a real Neon database yet, and the buttons on both sites may have slightly different names. If something doesn't match, stop and check before going on.

## Lecture 5b.1 — How the free database works

[Neon](https://neon.com) runs Postgres, the same database you already use. Its free plan has three limits that matter here:

- **1 GB of data.** Your whole backup file is about 0.1 MB, so you have lots of room.
- **100 "compute hours" a month.** At the smallest size, that's about 400 hours of being awake, and a month has about 730. So the database goes to sleep after 5 quiet minutes and wakes up when someone uses the app.
- **If the hours run out, the database stops until next month.** Lecture 5b.5 has three settings that let it sleep, so this shouldn't happen.

## Lecture 5b.2 — Create the database

### 🎯 Try it yourself

1. Sign up at [neon.com](https://neon.com). The free plan doesn't need a credit card.
2. Turn on **two-factor login** in your Neon account settings. Neon doesn't offer recovery codes, so keep the authenticator code in your password manager, not only on your phone.
3. Create a project:
   - **Name:** `menu-planner`
   - **Region:** AWS US East (Ohio)
   - **Postgres version: 16.** Open the Postgres part to find this. The default is newer, and your backup command can't copy a newer version than your own.
4. In the project's compute settings, set both the smallest and largest size to **0.25**. That makes your free hours last as long as possible.
5. Click **Connect**, and turn **off** the **Connection pooling** switch. Copying data needs a direct connection.
6. Keep that page open. The connection string there contains your database password, so treat it like one.

### ✅ Checkpoint

The project shows Postgres 16, and the connection string starts with `postgresql://` and does **not** contain `-pooler`.

## Lecture 5b.3 — Copy your data

Do [Lecture 5.3](05-choosing-and-configuring-a-host.md) with two changes:

- **In step 1, skip Trusted Sources.** Neon's free plan doesn't have it.
- **Use Neon's connection string** from the last lecture.

### ✅ Checkpoint

It ends with `All copied`, and the two sets of numbers match.

## Lecture 5b.4 — Set up both accounts

Do [Lecture 5.4](05-choosing-and-configuring-a-host.md) exactly as written.

### ✅ Checkpoint

The last query lists exactly two people, you and Joe.

## Lecture 5b.5 — Create the app

This is where the $5 a month starts.

### 🎯 Try it yourself

1. In DigitalOcean, create a new App, connect your GitHub account, and select this repo's `main` branch.
2. It should find your `Dockerfile` by itself. If it lists more than one way to build the app, keep the **Dockerfile** one. Leave the build and run commands empty, and check that the HTTP port is **8080**.
3. Choose the **512 MB** size with **one** container. Check that the total says about $5 a month, and don't add a database.
4. For the region, choose New York or the closest one to Ohio. Your app talks to the database a lot, so they should be near each other.
5. **Before the first deploy**, set these environment variables:

   | Variable | Value |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `JWT_SECRET` | from 1Password (mark as secret) |
   | `SPRING_DATASOURCE_URL` | see below |
   | `SPRING_DATASOURCE_USERNAME` | from Neon |
   | `SPRING_DATASOURCE_PASSWORD` | from Neon (mark as secret) |
   | `ANTHROPIC_API_KEY` | your real key (mark as secret) |
   | `JINA_API_KEY` | your real key (mark as secret) |
   | `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE` | `0` |
   | `SPRING_DATASOURCE_HIKARI_IDLE_TIMEOUT` | `60000` |
   | `SPRING_DATASOURCE_HIKARI_KEEPALIVE_TIME` | `0` |

   The last three let the database sleep. Without them, your app keeps connections open all day and checks on them, which never gives the database 5 quiet minutes. That would use up your free hours before the month ends.

   For `SPRING_DATASOURCE_URL`, take the pieces from Neon's connection string, which looks like this:

   ```
   postgresql://USERNAME:PASSWORD@HOST/DATABASE?sslmode=require&channel_binding=require
   ```

   and arrange them like this, with no username or password in it:

   ```
   jdbc:postgresql://HOST/DATABASE?sslmode=require
   ```

6. Deploy, and watch the build logs. If the build works but the app doesn't start, look at the runtime logs and check the variables for typos first.

### ✅ Checkpoint

- Your `*.ondigitalocean.app` address shows the login screen. You and Joe can both log in, and your meals and recipes are there.
- **Import one recipe from a photo.** That's the heaviest thing the app does. If the app restarts or the runtime logs say `OutOfMemoryError`, move up to the 1 GB size.
- The next day, look at the compute hours in Neon. They should go up only while someone is using the app. If they climb all day long, check the last three variables.

## Lecture 5b.6 — Your weekly backup

**This is the trade for saving $15 a month**, so put a repeating reminder on your calendar now. Also make a copy before any big change.

### 🎯 Try it yourself

Do steps 2 to 4 of [Lecture 7.6](07-post-deploy-and-ongoing.md), with Neon's connection string. That saves a copy, proves it works, and has you put it somewhere private outside the project.

### ✅ Checkpoint

You saw `Saved` and `Backup works`, and the counts look right.

### 🚨 If you ever need to restore

1. **Don't delete anything.** The damaged database can still be useful.
2. Create a second Neon project the same way as in Lecture 5b.2. It's free too.
3. Load your newest good copy into it. Set `LIVE_DB` to the **new** project's connection string (steps 2 and 3 of Lecture 5.3), then run this with your file's name:

```bash
docker exec -i -e LIVE_DB menu-planner-backend-postgres-1 sh -c 'psql "$LIVE_DB" -q --single-transaction -v ON_ERROR_STOP=1' < backup/live_backup_DATE_TIME.sql && echo "All copied"
```

4. In DigitalOcean, change the three variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` to the new project's, then redeploy.
5. Log in and check your data.

## What's different in Sections 6 and 7

- **Section 6:** where the checklist says DigitalOcean *managed* database, read "Neon project on Postgres 16, with a weekly backup reminder set". Turn on two-factor login for **Neon** too.
- **Lecture 7.5, forgotten password:** the steps are the same with Neon's connection string, and there's no Trusted Sources to check. You need to be able to get into your **Neon** account.
- **Lecture 7.6, backups:** skip step 1, and do the rest weekly instead of monthly.

---

**Next:** [Section 6 — Deploy Day Checklist →](06-deploy-day-checklist.md)
