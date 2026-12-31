« [Back to course overview](README.md)

# Section 3: Packaging Frontend + Backend Together

**Time:** ~30 min, and you can stop after any lecture · **Prerequisite:** Section 2

Nothing in this section changes your database, and nothing goes live yet.

## Lecture 3.1 — Why "one service" instead of two

On your computer, the app runs as two programs: Vite on port 5173 (the screens) and Spring Boot on port 8080 (the backend). That split is handy while you're writing code, because Vite shows your changes right away.

The live site doesn't need it. Instead, you'll build the React app into plain files once, and Spring Boot will serve those files alongside its API. That means one thing to deploy, one URL and one bill. There's also **no CORS to set up**, because the browser gets everything from the same place.

## Lecture 3.2 — What's missing today

Three things stand between you and that:

1. **Nothing puts the screens inside the backend.** `mvn package` builds only the backend.
2. **Your security settings would block the screens.** `SecurityConfig` asks for a login on almost every address, including the login page itself. A visitor would get error 403 instead of a login screen.
3. **DigitalOcean can't build Java by itself.** Java isn't on [its list of languages](https://docs.digitalocean.com/products/app-platform/reference/buildpacks/). It can build anything that comes with a **Dockerfile**, though.

A Dockerfile is a recipe for building your app: start with this, copy that, run this command. Docker follows it the same way on your computer and on DigitalOcean, so you can try the real thing at home first.

## Lecture 3.3 — Let the browser load the screens

### 🎯 Try it yourself

Open `src/main/java/com/menuplanner/security/SecurityConfig.java`. Find `.authorizeHttpRequests(auth -> auth` and add these two lines right below it, above the existing `.requestMatchers("/api/auth/**", ...`:

```java
                        .requestMatchers("/", "/index.html", "/assets/**", "/*.png",
                                "/favicon.ico", "/site.webmanifest").permitAll()
```

This opens only the page, its code and its icons. Those hold no household data. Your meals and recipes come from `/api/...`, which still needs a login.

### ✅ Checkpoint

Start the app the way you usually do. It works just as before. You'll see the real effect in Lecture 3.6.

## Lecture 3.4 — Say which Java version you use

`pom.xml` doesn't name a Java version, so it quietly uses Spring Boot's default, which is 17. That's also what's installed on your computer. Writing it down keeps your computer and the live build in step.

### 🎯 Try it yourself

1. In `pom.xml`, right after `</parent>`, add:

```xml
    <properties>
        <java.version>17</java.version>
    </properties>
```

2. The main `README.md` (in the project folder, not this one) is out of date. Under **Prerequisites**, change `Java 21+` to `Java 17+`, and `Node 18+` to `Node 20.19+`.

### ✅ Checkpoint

In IntelliJ, reload the Maven project if it asks. The app still starts.

## Lecture 3.5 — Refresh the frontend's package list

`frontend/package-lock.json` lists the exact packages your frontend uses. Yours names only the **Windows** versions of some build tools. DigitalOcean builds on Linux, so the build would fail there. A fresh list covers both.

It also clears 19 known security warnings in those packages. It brings small updates to React, Chakra and Vite too, so this step ends with a click around the app.

### 🎯 Try it yourself

1. Stop the frontend if it's running.
2. In **PowerShell**, from the project folder, go into `frontend`:

```powershell
cd frontend
```

3. Delete the old list and the downloaded packages. Both get made again in the next step:

```powershell
Remove-Item -Recurse -Force node_modules, package-lock.json
```

   If it says a file is in use, close anything still running the frontend and try again.

4. Download everything fresh:

```powershell
npm install
```

   A warning about `eslint` being deprecated is fine.

### ✅ Checkpoint

- `npm install` ends with `found 0 vulnerabilities`. (If a new problem has been found since this was written, you may see a small number instead. That won't stop you.)
- Still in `frontend`, run `npm run dev`. Start the backend the way you usually do, then open `http://localhost:5173` and click around: the week planner, dragging a meal, a recipe, the meal library. Everything looks and works as before.

**If something looks wrong**, you can go back. Stop the frontend, stay in the `frontend` folder, and restore the old list and its packages:

```powershell
git restore package-lock.json
npm ci
```

## Lecture 3.6 — Write the Dockerfile and try it

### 🎯 Try it yourself

**1. Make a file named `.dockerignore`** in the project folder, next to `pom.xml`:

```
*
!pom.xml
!src
!frontend
frontend/node_modules
frontend/dist
```

The `*` means "leave everything out", and each `!` line lets one thing back in. That keeps your database backups and private files out of the build, even if you add new ones later.

**2. Make a file named `Dockerfile`** in the same place. It has no ending like `.txt`:

```dockerfile
# 1. Build the React screens
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. Build the backend, with the screens inside it
FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY pom.xml ./
COPY src ./src
COPY --from=frontend /frontend/dist ./src/main/resources/static
RUN mvn -B package

# 3. Keep only what's needed to run
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=backend /app/target/menu-planner-0.0.1-SNAPSHOT.jar app.jar
USER nobody
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
```

Three things to notice:

- **The screens go into `static`**, the folder Spring Boot serves to browsers. This happens inside Docker, so no built files show up in your project.
- **`mvn package` runs your tests.** If one fails, the build stops, and a broken version can't go live.
- **`USER nobody`** runs the app without administrator rights.

**3. Build it.** With Docker Desktop running, from the project folder (if you're still in `frontend`, run `cd ..` first):

```powershell
docker build -t menu-planner .
```

Don't miss the dot at the end. The first time takes a few minutes, because it downloads Java, Maven and Node.

**4. Run it.** Stop the backend and frontend first, but leave your database running.

> ⚠️ **Features that use Claude won't work in this test run.** That's expected: this command doesn't pass in your API key. They'll work on the live site, where you set the key in Section 5.

This is one long line:

```powershell
docker run --rm --name menu-planner-test -p 8080:8080 -e SPRING_PROFILES_ACTIVE=prod -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/menu_planner -e SPRING_DATASOURCE_USERNAME=menu_user -e SPRING_DATASOURCE_PASSWORD=menu_pass menu-planner
```

This uses your production settings with your **local** database, so you'll see your real meals, and any change you make is saved as usual. `host.docker.internal` is how something inside Docker reaches your computer.

Wait for a line containing `Started MenuPlannerApplication`.

### ✅ Checkpoint

With Vite **not** running:

- `http://localhost:8080` shows your login screen. (It still offers sign-up. Section 4 fixes that.)
- You can log in and see your meals and recipes.
- `http://localhost:8080/swagger-ui.html` shows an error page, because Swagger is off in production.

When you're done, open a second PowerShell window and stop it:

```powershell
docker stop menu-planner-test
```

**This is the same build DigitalOcean will run.** If it works here, the hardest part of packaging is behind you.

## Lecture 3.7 — One thing you can skip

Many React tutorials add a controller that sends every unknown address back to `index.html`. That's for apps with many page addresses, using something like React Router. Yours has just one address, `/`, so you don't need it. If you ever add React Router, come back to this.

---

**Next:** [Section 4 — Security Hardening →](04-security-hardening.md)
