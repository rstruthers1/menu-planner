« [Back to course overview](README.md)

# Section 5c: Try It Live for a Month (DigitalOcean)

**Time:** 6 short sittings, then 5 minutes a week · **Prerequisite:** Sections 1–4 · **Do this instead of [Section 5](05-choosing-and-configuring-a-host.md) or [5b](05b-five-dollar-setup.md)**

**The plan:** put the app online the easy way, use it for a month, then decide. If it isn't worth the money, bring all your data home and stop paying.

| | Size | Cost |
|---|---|---|
| **App** | DigitalOcean App Platform, 512 MB | $5 a month |
| **Database** | DigitalOcean managed Postgres, smallest single node | $15 a month |
| **Total** | | **About $20 a month**, plus any tax |

There's no yearly commitment. You pay for the time each one exists, even when nobody is using it. Your Claude and Jina usage is billed separately, by them. To compare other setups, see the table in [Section 5b](05b-five-dollar-setup.md).

**Your local database is safe.** Lectures 5c.1 to 5c.7 only read it.

The commands for bringing your data home were tested on a throwaway copy of your database. The DigitalOcean and GoDaddy screens weren't tested, so a button may have a slightly different name. If something doesn't match, stop and check before going on.

## Lecture 5c.1 — Create your account

Nothing is charged yet.

### 🎯 Try it yourself

1. Sign up at [digitalocean.com](https://www.digitalocean.com). It needs a payment method before you can create anything. New accounts may get a small credit.
2. Turn on **two-factor login**. Where you do that depends on how you log in to DigitalOcean:
   - **With Google or GitHub:** turn it on in your Google or GitHub account. DigitalOcean's own two-factor login only works with an email and password. For Google, go to [myaccount.google.com/security](https://myaccount.google.com/security) and open **2-Step Verification**.
   - **With an email and password:** go to your DigitalOcean account page, scroll down to **Two-factor authentication**, and click **Set Up 2FA**.

   Either way, get the **backup codes**. Save them in your password manager, and keep a printed copy somewhere safe at home.
3. On the **Billing** page, open the **Spend alerts** tab and create an alert with a monthly budget of **$25**.

⚠️ **The alert only sends you a message. It doesn't stop anything or limit the bill.**

### ✅ Checkpoint

Two-factor login is on for the account you log in with, you have its backup codes, and your alert is listed.

## Lecture 5c.2 — Create the database

**This is where the $15 a month starts.** Try to finish Lectures 5c.2 to 5c.5 within a few days, so you aren't paying for a database you don't use yet.

### 🎯 Try it yourself

1. Go to **Databases**, then **Create Database**, and choose **PostgreSQL**.
2. Choose these:
   - **Version: 16**, the same as yours. Your backup command can't copy a newer version than your own.
   - **Edition:** Standard
   - **Region:** New York
   - **Size:** **Shared CPU**, **Regular** (Disk: SSD), 1 GB of memory, and one node with no standby
   - **Storage:** the smallest. **Storage autoscaling** is on by default. It can raise your bill if the storage ever fills up, which is very unlikely with a database this small, so either choice is fine.
   - **Name:** `menu-planner-db`

   You can move to a newer version or a bigger size later, but you can't go back to an older version.
3. Check that the total says about **$15 a month** before you click create. It takes a few minutes.
4. Under the database's **Trusted Sources**, add your own computer. From then on, only what's on that list can connect, and it still needs the password.

   If it says `invalid ip format`, get your address with this command, and paste in the four numbers with dots that it prints:

```bash
curl.exe -4 https://api.ipify.org
```

5. DigitalOcean installs small updates during a weekly window. In **Settings**, choose a time when you're both asleep.

Don't pick a "dev database". It's cheaper, but you couldn't copy your data in from your computer.

### ✅ Checkpoint

The database says it's ready, shows version 16, and lists your computer under Trusted Sources.

## Lecture 5c.3 — Copy your data up

Do this while the live database is still empty.

### 👤 First, give the app its own database and user

DigitalOcean starts you with a database named `defaultdb` and a user named `doadmin`, who can do anything on the whole server. Your app shouldn't use either one. With its own user, a mistake or a leaked password can do less harm.

1. In DigitalOcean, open your database and choose the **Users & Databases** tab.
2. Under **Add new database**, type `menu_planner` and save.
3. Under **Add new user**, type `menu_app` and save.
4. A new user isn't allowed to create tables, so give it permission. In **Git Bash**, from the project folder, with your local database running:

```bash
bash scripts/allow-app-user.sh
```

   It asks for five answers from **Connection Details**. Choose **Public network**, **Connection parameters**, database `menu_planner` and user `doadmin`. Paste with **right-click** or **Shift+Insert**.

You want to see `DONE`. **This is the only time you need `doadmin`.**

**You need a separate database, not a separate schema.** A schema is like a folder inside a database. The standard one, `public`, is fine, and it's what your local database uses.

### 🔑 The password for `menu_app`

**You don't make this one up.** DigitalOcean makes a long, random one for you.

1. In **Connection Details**, change the user to `menu_app`. The password there is now the one for `menu_app`. Click **copy** or **show**.
2. Save it in 1Password, for example as `Menu Planner – PROD – database (menu_app)`.

You'll use it to test the connection, to copy your data, and in the app's settings. There are two kinds of password, so don't mix them up:

| Password | Who uses it |
|---|---|
| The one for `menu_app` | Only the app, to reach its database |
| Yours and Joe's | The two of you, on the login screen. You'll set those in Lecture 5c.4 |

**If it ever leaks,** go to **Users & Databases**, open the **…** menu beside `menu_app`, and choose **Reset password**. Then put the new one in the app's settings too, in `SPRING_DATASOURCE_PASSWORD`, or the live site can't reach its database.

### 🔌 Next, test the connection

This only looks. It doesn't copy or change anything.

1. In DigitalOcean, open the database's **Connection Details**, and choose **Public network**, **Connection parameters**, database `menu_planner` and user `menu_app`. The password is different from the last one.
2. In **Git Bash**, from the project folder, with your local database running:

```bash
bash scripts/test-live-db.sh
```

3. It asks for the host, port, database, username and password. Paste with **right-click** or **Shift+Insert**, and press Enter to accept an answer shown in [brackets]. Nothing shows when you paste the password.

You want to see `IT WORKED`, `User: menu_app`, a version that starts with 16, `Encrypted: yes` and `Tables: 0`. If it doesn't connect, it suggests what to try. **Don't go on until it works.**

You can run this again anytime, such as when a backup can't connect. After your data is copied, it's normal for it to say there are tables.

### 🎯 Try it yourself: copy your data

1. Stop your local app, but keep your local database running.
2. In the same Git Bash window, run:

```bash
bash scripts/copy-data-to-live.sh
```

It asks for the same five answers, then pauses before each step:

| Step | What it does |
|---|---|
| 1 | Connects to the live database |
| 2 | Makes sure it's empty, and stops if it isn't |
| 3 | Makes a copy of your **local** data in `backup/for-live-site.sql` |
| 4 | Loads that copy into the **live** database, after you type `yes` |
| 5 | Checks that every table has the same number of rows in both places |

Your local database is only read. Nothing live changes until step 4, and step 4 is all or nothing: if anything goes wrong, the live database stays empty and you can run the script again.

To see the commands it uses, or do it by hand, look at [Lecture 5.3](05-choosing-and-configuring-a-host.md).

### ✅ Checkpoint

It ends with `DONE`, and the numbers of meals, menu entries and recipes look right.

## Lecture 5c.4 — Set up both logins

There are two ways to connect. **Pick one.** They do the same thing.

### 🎯 Way 1: IntelliJ

1. In IntelliJ's **Database** window, add a **PostgreSQL** data source. Use the host and port from **Connection Details** (**Public network**), with database `menu_planner`, user `menu_app` and the password from 1Password.
2. Name it `LIVE - menu planner`, and give it a color, like red. Your local and live databases look exactly the same inside, so this helps you not mix them up.
3. Click **Test Connection**, then save. If it complains about SSL, set the SSL mode to **require**.
4. Open a console on it and check where you are. **If it says `menu_user`, stop: that's your local database.**

```sql
SELECT current_user, current_database();
```

   You want `menu_app` and `menu_planner`.

5. In that console, do [Lecture 5.4](05-choosing-and-configuring-a-host.md), but **skip its step 2**, because you're already connected. It gives you and Joe new, strong passwords. IntelliJ says `1 row affected` where the lecture says `UPDATE 1`.
6. If the console is set to **Tx: Manual**, click the **Commit** check mark after each change, or it won't be saved.
7. Clear the console when you're done. IntelliJ keeps what you type there.

### 🎯 Way 2: Git Bash

1. The commands in Lecture 5.4 need the live database's **connection string**, which contains the password. In Connection Details, choose **Public network**, **Connection string**, database `menu_planner` and user `menu_app`. Then use the copy button.

2. In Git Bash, run this line by itself:

```bash
read -rs LIVE_DB && export LIVE_DB
```

   It waits for you, and looks stuck. Paste the connection string with **right-click** or **Shift+Insert**, and press Enter. Nothing shows as you paste. This puts the string in a box named `LIVE_DB`, which lasts until you close the window.

3. Check that the box is filled. It should say `postgresql` and around 100 characters or more:

```bash
echo "${LIVE_DB%%:*}, ${#LIVE_DB} characters"
```

4. In that same window, do [Lecture 5.4](05-choosing-and-configuring-a-host.md). It gives you and Joe new, strong passwords.

**If you ever see `role "root" does not exist`,** the box is empty. Do step 2 of this way again.

### ✅ Checkpoint

The last query there lists exactly two people, you and Joe.

## Lecture 5c.5 — Create the app

**This is where the $5 a month starts.**

### 🎯 Try it yourself

1. Click **Create**, then **App Platform**. Connect your GitHub account, then choose this repo and the `main` branch.
2. It should find your `Dockerfile` by itself. If it lists more than one way to build the app, keep the **Dockerfile** one. Leave the build and run commands empty.
   **Turn Autodeploy off**, so the live site changes only when you say so. Lecture 5c.7 explains how to update it.
3. Check these:
   - **Name:** something like `home-menu-planner`. It becomes part of your public web address, so leave out anything personal.
   - **Size:** 512 MB, **one** container, about $5 a month. It may start on something bigger. If the total says $24, edit the size and the number of containers.
   - **Public HTTP port:** 8080
   - **Region:** New York, the same as the database
   - **Don't add or attach a database here.** You already made yours, and the variables below tell the app how to reach it.
4. **Before the first deploy**, add these environment variables. Choose **Encrypt** for the ones marked 🔒:

   | Variable | Value |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `JWT_SECRET` 🔒 | from 1Password |
   | `SPRING_DATASOURCE_URL` | see below |
   | `SPRING_DATASOURCE_USERNAME` | `menu_app`, **not** `doadmin` |
   | `SPRING_DATASOURCE_PASSWORD` 🔒 | the password for `menu_app`, from 1Password |
   | `ANTHROPIC_API_KEY` 🔒 | a key just for the live site, such as `menu-planner-prod`. Save it in 1Password when you make it, because it's shown only once. |
   | `JINA_API_KEY` 🔒 | your real key (optional) |

   For `SPRING_DATASOURCE_URL`, use the host and port from Connection Details. Leave the username and password out of it:

   ```
   jdbc:postgresql://HOST:PORT/menu_planner?sslmode=require
   ```

   Don't lose the end of it. `/menu_planner?sslmode=require` has to be there.

5. Check that the total is about **$5**, then create the app. The build takes several minutes.
6. **While it builds**, open your database and add the app to its **Trusted Sources**. Keep your home address on the list. Until the app is there, it can't reach the database, and the deploy fails.
7. "Waiting for service" can take a few minutes, because the app starts slowly on the small size. If the deploy fails, click **Deploy** again once you've fixed the cause.

**If the deploy fails or something doesn't work**, open the app's **Deploy Logs** or **Runtime Logs** and find the last `Caused by:` line, or the newest error:

| The log says | What to fix |
|---|---|
| `Connection timed out` or `Connection refused` | Add the app to Trusted Sources, or fix the port |
| `claims to not accept jdbcUrl` | `SPRING_DATASOURCE_URL` is incomplete. Check the start, the end, and for stray spaces |
| `UnknownHostException` | The host in `SPRING_DATASOURCE_URL` has a typo |
| `password authentication failed` | Check the username and password variables |
| `invalid x-api-key` | The app runs, but the Claude key is wrong. Paste it again, or make a new one |
| `credit balance is too low` | Add credits under **Billing** in the Claude Console |
| `OutOfMemoryError` | Move up to the 1 GB size, which costs more |

The week helper says "Check that ANTHROPIC_API_KEY is set" for **any** failure, so trust the log instead.

Take out passwords, keys and the host name before you share a log with anyone.

### ✅ Checkpoint

- Your `*.ondigitalocean.app` address shows the login screen, with no sign-up option.
- You and Joe can both log in, and your meals and recipes are there.
- Add a test recipe, reload the page, and see that it's still there.
- The week helper makes suggestions. That shows the Claude key works.
- **Import one recipe from a photo.** That's the heaviest thing the app does. If the app restarts or the log says `OutOfMemoryError`, move up to the 1 GB size, which costs more.

## Lecture 5c.6 — Use your own domain (optional)

You can use the domain you bought from GoDaddy. You can also skip this for the trial, because the `ondigitalocean.app` address works fine, and add it if you decide to keep the site.

**First, pick one address.** Use that exact same name in DigitalOcean and in GoDaddy.

| Address | What you add in GoDaddy |
|---|---|
| The plain name, like `yourdomain.com` | two `A` records (Way 1) |
| A word in front, like `menu.yourdomain.com` | one `CNAME` record (Way 2) |

Way 2 is fewer steps. Way 1 is a nicer address, and it replaces any website already at the plain name.

**Save a copy of your GoDaddy records first**, using the export choice on the **DNS** page. Then you can always see what was there.

### 🎯 Both ways: add it in DigitalOcean

1. Open your app, then **Networking**, then **Domains**, then **Add domain**.
2. Type the address you picked.
3. Choose **You manage your domain**. That keeps your domain's settings at GoDaddy.
4. It shows a `CNAME` address ending in `ondigitalocean.app`. Way 2 needs it. For Way 1, ignore it, because GoDaddy can't use a `CNAME` for a plain name.
5. **Save.**

### 🎯 Way 1: the plain name

1. In GoDaddy, open your domain and find **Forwarding**. If there's an entry for your domain, delete it. Until you do, GoDaddy won't let you delete the old `A` records.
2. Open **DNS** and delete any old `A` records named `@`. Look for one that says **Parked** too. That's GoDaddy's placeholder page, and it can come back after you delete the forwarding.
3. Add these two records. `@` means "the domain itself":

   | Type | Name | Value |
   |---|---|---|
   | `A` | `@` | `162.159.140.98` |
   | `A` | `@` | `172.66.0.96` |

   They're DigitalOcean's **public static ingress IPs**. Check that they still match [DigitalOcean's page](https://docs.digitalocean.com/products/app-platform/how-to/add-ip-address/).

4. Save, and refresh the page. Those should be the **only** two `A` records named `@`.

### 🎯 Way 2: a word in front

In GoDaddy, open **DNS**, then **Add New Record**:

| Field | Value |
|---|---|
| **Type** | `CNAME` |
| **Name** | just `menu`, not the whole address |
| **Value** | the address DigitalOcean showed you |
| **TTL** | leave it as it is |

### 🎯 Optional: make `www` work too

Without this, `www.yourdomain.com` shows "This site can't provide a secure connection", even though the plain name works. DigitalOcean treats it as a separate address.

1. In GoDaddy's **DNS** page, edit the `CNAME` record named `www`, or add one. For the value, use your app's address ending in `ondigitalocean.app`.
2. In DigitalOcean, click **Add domain** again, type `www.yourdomain.com`, and choose **You manage your domain**. Keep the plain one there too.

Your browser treats the two as different sites, so you'd log in to each one separately. Pick one to bookmark.

### Leave these alone

- **The name servers (`NS` records).** Some advice says to change them to `ns1.digitalocean.com`. That's for the *other* choice, where DigitalOcean manages your domain. It would stop your email until you entered all those records again.
- **`MX`, `TXT` and `SRV` records.** They're usually for email.

### Then wait

It often works within an hour, but can take up to 3 days. DigitalOcean shows **Pending** or **Configuring**, and may say the domain "seems to be hosted on Cloudflare but does not actually point to this app." You don't need a Cloudflare account. That can just mean it still sees the old records.

**Try the address itself now and then**, because it can start working before the status says **Active**.

**If it doesn't connect,** check what the world sees:

```bash
nslookup yourdomain.com
```

For Way 1, it should list only the two numbers above. Any others are old ones that haven't cleared, or that you still need to delete.

Also check GoDaddy for two things. **DNSSEC** has to be off, because App Platform doesn't support it. And if there are any **CAA** records, they need to allow both `letsencrypt.org` and `pki.goog`.

Your app's code doesn't need any changes.

### ✅ Checkpoint

Your address, starting with `https://`, shows the login screen with no security warning. You'll need to log in again, because it's a new address to your browser.

## Lecture 5c.7 — During the month

**The live site is now the real one.** Add new recipes and menus there. Your local copy won't get them, because the two databases don't sync.

### Updating the live site

With Autodeploy off, pushing to GitHub only saves your work there. The live site stays on the old version until you click **Deploy**. If a change isn't showing up, check that first.

**Deploy puts everything on `main` online**, finished or not. So keep unfinished code on a branch:

| Kind of change | Where |
|---|---|
| Tutorial or README edits | straight to `main` |
| Code changes | a branch, merged into `main` when it works and the tests pass |

```bash
git switch -c my-new-feature        # start a branch
# code, test and commit as usual
git push -u origin my-new-feature   # save it to GitHub
git switch main
git merge my-new-feature
git push
```

When you want it live:

1. Run your tests.
2. If there's a new Liquibase file, save a backup first (step 2 below). It changes the live database as soon as the app starts.
3. Open the app in DigitalOcean and click **Deploy**. It may be under **Actions**.
4. Log in and check that it works.

**If the site still looks old after a deploy:**

1. Refresh the page first. On an Android phone, that's **⋮**, then **↻**.
2. In the app's **Activity**, check that the deploy finished, and that it used your newest commit.
3. If it did, DigitalOcean may have reused a saved piece of an older build. Click **Actions**, then **Force rebuild and deploy**, and tick **Clear build cache**. It takes longer, because it builds everything fresh.

**Restart** doesn't help here. It only starts the same version again.

Branches don't separate your **local database**. If a branch adds a Liquibase file and you run the app, your local database keeps that change after you switch back to `main`.

### 🎯 Try it yourself

1. Put two reminders on your calendar: one that repeats **every week** for a backup, and one for **3½ weeks from now** that says "Keep the live site?"

2. Each week, save a copy. In Git Bash, from the project folder, with your local database running:

```bash
bash scripts/backup-live-db.sh
```

   It asks for the same five answers as the other scripts: host, port, database, username and password. Then it does three steps:

   - **Connects** to the live database. It only reads it.
   - **Saves a copy** in `backup/`, with the date in its name.
   - **Proves the copy works**, by loading it into a temporary database and counting every table. Your local database isn't touched.

   If anything goes wrong, it says `NO BACKUP WAS SAVED` and why.

   If it can't connect, your home internet address has probably changed, which is normal. Run `curl.exe -4 https://api.ipify.org` to get the new one, add it under **Trusted Sources**, and remove your old one. Leave the app's entry alone. The live site keeps working the whole time.

3. Copy that file somewhere private outside the project. It holds your login details.

4. Look at the DigitalOcean **Billing** page while you're there.

DigitalOcean also backs up the database by itself every day, and keeps 7 days. If one of you forgets a password, use [Lecture 7.5](07-post-deploy-and-ongoing.md).

### ✅ Checkpoint

You saw `DONE`, and the numbers of meals, recipes and menu entries look right.

## Lecture 5c.8 — Decide

| What you noticed | What to do |
|---|---|
| You both use it away from home | **Keep it.** Nothing to change. Go on to [Section 7](07-post-deploy-and-ongoing.md), where backups become monthly |
| You like it, but $20 is too much | Look at the $5 setup in [Section 5b](05b-five-dollar-setup.md) |
| You hardly used it | **Bring it home** with the next lecture |

## Lecture 5c.9 — Bring everything home and stop paying

⚠️ **Do these in order, and delete nothing in DigitalOcean until Part 4.** Deleting the database there also deletes all its automatic backups, and that can't be undone.

Your old local database isn't deleted either. It gets a new name, so you can go back to it.

### Part 1: Save a last copy

Stop using the live site, and ask Joe to stop too. Then make one more backup, and write down the three numbers it shows:

```bash
bash scripts/backup-live-db.sh
```

When it says `DONE`, run this in the same window. It should show the file you just made:

```bash
LIVE_COPY=$(ls -t backup/live_backup_*.sql | head -1); echo "$LIVE_COPY"
```

**Keep that window open** for Part 2.

### Part 2: Load it beside your local database

```bash
docker exec menu-planner-backend-postgres-1 createdb -U menu_user menu_planner_from_live
docker exec -i menu-planner-backend-postgres-1 psql -U menu_user -d menu_planner_from_live -q --single-transaction -v ON_ERROR_STOP=1 < "$LIVE_COPY" && echo "All copied"
```

Now count what's in it:

```bash
docker exec menu-planner-backend-postgres-1 psql -U menu_user -d menu_planner_from_live -c 'select (select count(*) from meal) meals, (select count(*) from recipe) recipes, (select count(*) from menu_entry) menu_entries'
```

These should be the same three numbers the backup showed.

**If you didn't see `All copied`, or the numbers don't match, stop here.** Nothing has changed yet.

### Part 3: Switch your local app to it

1. Stop your local app, and close any database window in IntelliJ.
2. Swap the names:

```bash
docker exec menu-planner-backend-postgres-1 psql -U menu_user -d postgres --single-transaction -v ON_ERROR_STOP=1 -c 'ALTER DATABASE menu_planner RENAME TO menu_planner_before_live' -c 'ALTER DATABASE menu_planner_from_live RENAME TO menu_planner' && echo "Swapped"
```

   If it says the database `is being accessed by other users`, something is still connected. Nothing changed, so close it and try again.

3. Start your local app the usual way. Log in with your **live** password, because the logins came home too.
4. Look for the newest recipe and menu you added on the live site.

**To undo the swap**, stop the app again and run:

```bash
docker exec menu-planner-backend-postgres-1 psql -U menu_user -d postgres --single-transaction -v ON_ERROR_STOP=1 -c 'ALTER DATABASE menu_planner RENAME TO menu_planner_from_live' -c 'ALTER DATABASE menu_planner_before_live RENAME TO menu_planner' && echo "Swapped back"
```

### Part 4: Stop the charges

Before you start, check all three:

- [ ] Your newest recipes and menus show up in your local app
- [ ] The last `live_backup` file is saved in `backup/`
- [ ] A copy of that file is somewhere private outside the project

Then:

1. If you used your own domain, remove it from the app (**Networking**, then **Domains**). Then delete the records you added in GoDaddy (the two `A` records, or the `CNAME`), so your domain doesn't point at something you no longer own.
2. Destroy the **app**.
3. Destroy the **database**. It's separate, and **it keeps charging if you only delete the app**.
4. Look at the **Billing** page. There will be one last bill for the time you used.

### ✅ Checkpoint

DigitalOcean shows no apps and no databases, and your local app has everything. A few days later, check that the billing amount has stopped going up.

If you want to try again someday, your code is still ready. Start from Lecture 5c.2.
