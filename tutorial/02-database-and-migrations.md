« [Back to course overview](README.md)

# Section 2: Database & Migrations

**Time:** ~20 min · **Prerequisite:** Section 1

## Before you start: your data is safe

Nothing in this section deletes your local data. You'll only edit Java files. Still, make a backup first, so you can relax.

### 🎯 Try it yourself

In **Git Bash**, from the project folder, with the database running:

```bash
docker exec menu-planner-backend-postgres-1 pg_dump -U menu_user menu_planner > "backup/menu_planner_backup_$(date +%Y-%m-%d_%H%M).sql"
ls -l backup
```

### ✅ Checkpoint

There's a new file with today's date, more than 100,000 bytes in size. Git ignores it, so it won't go to GitHub. Copy it somewhere private outside the project too, because it holds your login details.

**What can really lose data.** Don't run these:

- `docker compose down -v` (the `-v` deletes the database; plain `docker compose down` is fine)
- Deleting the `menu_planner_data` volume in Docker Desktop, or using its "Clean / Purge data"
- SQL that starts with `DROP`, `TRUNCATE` or `DELETE`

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

## Lecture 2.2 — Taking the database changes out of the seeder

`HouseholdSeeder` adds columns, fills in missing households and even deletes duplicate menu entries, every time the app starts. All of that was needed once. Now Liquibase creates those columns (they're in `001-initial-schema.sql`), and saving a menu entry already prevents duplicates.

### 🎯 Try it yourself

Replace everything in `src/main/java/com/menuplanner/util/HouseholdSeeder.java` with:

```java
package com.menuplanner.util;

import com.menuplanner.domain.AppUser;
import com.menuplanner.domain.Household;
import com.menuplanner.repository.AppUserRepository;
import com.menuplanner.repository.HouseholdRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class HouseholdSeeder implements CommandLineRunner {

    private final HouseholdRepository householdRepository;
    private final AppUserRepository appUserRepository;

    public HouseholdSeeder(HouseholdRepository householdRepository,
                           AppUserRepository appUserRepository) {
        this.householdRepository = householdRepository;
        this.appUserRepository = appUserRepository;
    }

    @Override
    public void run(String... args) {
        Household struthers = householdRepository.findByName("Struthers")
                .orElseGet(() -> {
                    Household h = new Household();
                    h.setName("Struthers");
                    return householdRepository.save(h);
                });

        addPersonIfMissing("Rachel", struthers);
        addPersonIfMissing("Joe", struthers);
    }

    private void addPersonIfMissing(String name, Household household) {
        if (appUserRepository.existsByNameAndHousehold(name, household)) return;
        AppUser person = new AppUser();
        person.setName(name);
        person.setHousehold(household);
        appUserRepository.save(person);
    }
}
```

### ✅ Checkpoint

Restart the backend. It starts cleanly, and your meals, recipes and past menus are all still there.

## Lecture 2.3 — Retiring the old data loaders

Two more classes run at startup and have finished their jobs:

- `MenuEntryExcelLoader` fills an *empty* database from `menu_seed.xlsx`. Yours isn't empty, so it does nothing now.
- `MealMigrationRunner` moved old menu entries into the `meal` table. That's done.

**So how will your data get to the live site?** You'll copy a backup straight into the live database, in Lecture 5.3. Everything comes along, including recipes, ingredients and cookbooks. Your household's data never goes on GitHub, and your local database is only read.

### 🎯 Try it yourself

1. Replace everything in `src/main/java/com/menuplanner/MenuPlannerApplication.java` with:

```java
package com.menuplanner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class MenuPlannerApplication {
    public static void main(String[] args) {
        SpringApplication.run(MenuPlannerApplication.class, args);
    }
}
```

2. Delete these three files. Git remembers them if you ever want them back:
   - `src/main/java/com/menuplanner/util/MenuEntryExcelLoader.java`
   - `src/main/java/com/menuplanner/util/MealMigrationRunner.java`
   - `src/main/resources/data/menu_seed.xlsx`

3. In `pom.xml`, delete the three Excel `<dependency>` blocks and the comment above each: `poi-ooxml`, `poi-ooxml-schemas` and `xmlbeans`. Nothing else uses them. Then click IntelliJ's "Load Maven Changes" button.

### ✅ Checkpoint

- `mvn test` passes.
- Restart the backend. Your data is all still there, because it lives in the database, not the spreadsheet.

## Lecture 2.4 — What Liquibase does with a copied database

The backup includes `databasechangelog`, Liquibase's list of the changes it has already made. When the live app starts on the copied data, Liquibase reads that list, sees that everything is done, and leaves the tables alone.

From now on, change tables only by adding a **new** numbered file in `db/changelog/`. Never edit one that has already run, or the app will refuse to start.

## Lecture 2.5 — Backups aren't a "someday" feature once you're live

You already have `backup/backup.ps1` producing timestamped local dumps. That's good for local development, but once your data lives on DigitalOcean's managed Postgres, a backup that only runs when *you* remember to run it on *your* machine isn't a real backup strategy for production data (yours, but also Joe's, once he's using it).

This course doesn't implement automated backups — that's a legitimate Section 8 for later — but don't let deploy day pass without at least checking DigitalOcean's managed database plan details for automatic daily backups (most tiers include them) so you know what you're getting before you need it.

### ✅ Checkpoint

Before moving on, you should know the answer to: "If the production database were deleted tomorrow, what's my actual recovery point?" If the honest answer is "nothing," note it in [Section 6's checklist](06-deploy-day-checklist.md) rather than letting it slide.

---

**Next:** [Section 3 — Packaging Frontend + Backend Together →](03-packaging-frontend-and-backend.md)
