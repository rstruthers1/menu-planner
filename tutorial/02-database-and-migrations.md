« [Back to course overview](README.md)

# Section 2: Database & Migrations

**Time:** ~20 min · **Prerequisite:** Section 1

## Lecture 2.1 — The core problem: your schema currently has three different owners

In local dev, three separate things can change your database schema on startup:

1. **Liquibase** — the correct one. Versioned SQL files in `src/main/resources/db/changelog/`, tracked in a `databasechangelog` table so each migration runs exactly once, ever.
2. **`HouseholdSeeder.run()`** (`src/main/java/com/menuplanner/util/HouseholdSeeder.java`) — runs raw JDBC on *every single startup*:
   ```java
   jdbc.execute("ALTER TABLE meal ADD COLUMN IF NOT EXISTS household_id bigint REFERENCES household(id)");
   jdbc.execute("ALTER TABLE meal ADD COLUMN IF NOT EXISTS shared boolean NOT NULL DEFAULT false");
   ```
3. **`MenuEntryExcelLoader`** — still wired into `MenuPlannerApplication` as a `CommandLineRunner`, reading `menu_seed.xlsx` and inserting rows on every startup.

Locally, this "just works" because `IF NOT EXISTS` makes the `ALTER TABLE` calls harmless after the first run, and the Excel loader presumably checks for existing data before re-inserting. But it means your schema isn't actually *fully* described by the Liquibase changelog — some of it lives in Java code that runs conditionally at boot. That's fine for a solo local project. It's a liability the moment a second person (Joe) or a second environment (production) enters the picture, because:

- You can't look at `db/changelog/` and know the real current schema — you'd also have to read `HouseholdSeeder`.
- A managed production Postgres database (Section 5) is not something you want a `CommandLineRunner` doing ad-hoc `ALTER TABLE` calls against on every deploy — one typo away from a bad time, with no rollback path the way a Liquibase changeset has.

## Lecture 2.2 — Folding the seeder's DDL into Liquibase

The `household_id` and `shared` columns the seeder adds are permanent parts of your schema now, not a one-time migration step — they belong in the changelog, not in application code.

### 🎯 Try it yourself

1. Confirm the columns already exist as real Liquibase-managed columns by checking `Meal.java` — if `household` and `shared` are mapped with `@Column` annotations and Liquibase already created them in `001-initial-schema.sql` or a later changeset, the `ALTER TABLE ... IF NOT EXISTS` calls in `HouseholdSeeder` are now dead code left over from before Liquibase existed. Grep for it:
   ```bash
   grep -rn "household_id\|ADD COLUMN" src/main/resources/db/changelog/*.sql
   ```
2. If the columns are already Liquibase-managed (likely, since migrations up to `017` exist), delete the two `jdbc.execute("ALTER TABLE ...")` lines from `HouseholdSeeder.java` entirely. Don't replace them with anything — Liquibase already owns column creation.
3. Run `mvn spring-boot:run` locally afterward and confirm the app still starts cleanly and households still work.

### ✅ Checkpoint

`HouseholdSeeder.java` should contain *zero* `jdbc.execute(...)` DDL calls when you're done — only the `AppUser`/`Household` row inserts, which are data, not schema.

## Lecture 2.3 — Retiring the Excel loader

The plan (from your earlier deployment-planning session) was: export your current local data into a Liquibase seed migration, then delete `MenuEntryExcelLoader` and its `menu_seed.xlsx` dependency entirely. The reasoning holds up: a production server has no reason to re-parse a spreadsheet on every boot when the data already lives in the database. It also means one less moving part that could fail on a platform where the JAR might not even have the Excel file bundled correctly.

### 🎯 Try it yourself

1. Export your current data:
   ```bash
   docker exec -it <postgres-container-name> pg_dump -U menu_user -d menu_planner --data-only --table=meal --table=menu_entry --table=household > tutorial-export.sql
   ```
   (Use your `backup/backup.ps1` script if it already does something equivalent — check it first rather than duplicating logic.)
2. Turn the relevant `INSERT` statements into a new changelog file, e.g. `018-seed-data.sql`, following the `--liquibase formatted sql` / `--changeset` header style used in `017-add-tag-table.sql`.
3. Add it to `db.changelog-master.yaml`.
4. Remove the `MenuEntryExcelLoader` bean wiring from `MenuPlannerApplication.java`, then delete `MenuEntryExcelLoader.java` and `menu_seed.xlsx` once you've confirmed the seed migration reproduces your data on a fresh database.

### ✅ Checkpoint

Spin up a *fresh* Postgres (or a throwaway database name) and run the app against it. Your meals and menu history should appear from the Liquibase seed migration alone — no Excel file involved. This is also the real test of "would a brand-new production database come up correctly."

## Lecture 2.4 — `weather_record` on purpose stays out of the seed

One deliberate exception: `weather_record` doesn't need seeding. It's a cache table — Open-Meteo repopulates it on demand as the app requests weather for dates it hasn't seen. Don't spend time exporting it; an empty table is the correct starting state.

## Lecture 2.5 — Backups aren't a "someday" feature once you're live

You already have `backup/backup.ps1` producing timestamped local dumps. That's good for local development, but once your data lives on DigitalOcean's managed Postgres, a backup that only runs when *you* remember to run it on *your* machine isn't a real backup strategy for production data (yours, but also Joe's, once he's using it).

This course doesn't implement automated backups — that's a legitimate Section 8 for later — but don't let deploy day pass without at least checking DigitalOcean's managed database plan details for automatic daily backups (most tiers include them) so you know what you're getting before you need it.

### ✅ Checkpoint

Before moving on, you should know the answer to: "If the production database were deleted tomorrow, what's my actual recovery point?" If the honest answer is "nothing," note it in [Section 6's checklist](06-deploy-day-checklist.md) rather than letting it slide.

---

**Next:** [Section 3 — Packaging Frontend + Backend Together →](03-packaging-frontend-and-backend.md)
