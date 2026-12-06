« [Back to course overview](README.md)

# Section 3: Packaging Frontend + Backend Together

**Time:** ~20 min · **Prerequisite:** Section 2

## Lecture 3.1 — Why "one service" instead of two

Right now, local dev runs two separate processes: Vite on port 5173 (frontend) proxying `/api` calls to Spring Boot on port 8080 (backend). That split exists purely for developer convenience — Vite's hot-reload makes frontend iteration fast.

In production, you decided against keeping that split (see the locked-in decisions in the course overview). Instead: build the React app into static files once, and have Spring Boot serve those files directly alongside its API. One deployable JAR, one DigitalOcean service, one URL, and — the biggest practical win — **no CORS configuration to write or debug**, because the browser sees everything coming from the same origin.

The alternative (separate frontend host + separate backend host) is a completely valid pattern used all over the industry, but it means configuring CORS headers, managing two deploys that have to stay in sync, and paying for two hosted services instead of one. For a household app with a handful of users, that complexity buys you nothing.

## Lecture 3.2 — The gap: nothing builds the frontend today

Check `pom.xml` — there's no `frontend-maven-plugin`, no `exec-maven-plugin`, nothing that touches `frontend/` at all. Today, `mvn package` builds a JAR containing only the backend. The React app is built separately (`npm run build` inside `frontend/`) and nothing consumes its output. If you deployed the current JAR as-is, the API would work and the website would 404.

## Lecture 3.3 — Wiring the build together

The standard approach: `frontend-maven-plugin` installs a pinned Node version and runs `npm install` / `npm run build` as part of `mvn package`, outputting the build directly into `src/main/resources/static/` — the folder Spring Boot serves as static content automatically, with zero extra controller code needed for the files themselves.

### 🎯 Try it yourself

Add this plugin to `pom.xml`'s `<plugins>` section (alongside `spring-boot-maven-plugin` and `liquibase-maven-plugin`):

```xml
<plugin>
    <groupId>com.github.eirslett</groupId>
    <artifactId>frontend-maven-plugin</artifactId>
    <version>1.15.1</version>
    <configuration>
        <workingDirectory>frontend</workingDirectory>
    </configuration>
    <executions>
        <execution>
            <id>install node and npm</id>
            <goals><goal>install-node-and-npm</goal></goals>
            <configuration><nodeVersion>v20.11.1</nodeVersion></configuration>
        </execution>
        <execution>
            <id>npm install</id>
            <goals><goal>npm</goal></goals>
        </execution>
        <execution>
            <id>npm run build</id>
            <goals><goal>npm</goal></goals>
            <configuration><arguments>run build</arguments></configuration>
        </execution>
    </executions>
</plugin>
```

Then point Vite's build output at Spring's static folder — in `frontend/vite.config.js`, add a `build.outDir`:

```js
export default defineConfig({
  // ...existing config
  build: {
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
  },
})
```

Run `mvn package` and confirm `target/menu-planner-0.0.1-SNAPSHOT.jar` now contains an `index.html` and `assets/` folder under `BOOT-INF/classes/static/` (you can check with `jar tf target/*.jar | grep static`).

### ✅ Checkpoint

Run the built JAR standalone — `java -jar target/menu-planner-0.0.1-SNAPSHOT.jar` — and load `http://localhost:8080` in a browser (with Postgres running via `docker compose up -d` first). You should see the actual app, not a 404 or a raw JSON response, with **no Vite dev server running at all.**

## Lecture 3.4 — Why you don't need an SPA fallback controller

Many React tutorials tell you to add a controller that forwards every unmatched route back to `index.html`, to support client-side routing (so refreshing `/some/deep/route` doesn't 404). Per your own `CLAUDE.md`: *"No React Router; single-page, no client-side routing."* There's only one route — `/` — so Spring's default static-resource handling covers it with nothing extra to write. This is a case where skipping a "best practice" is correct, because the problem it solves doesn't exist in this app.

If you ever add React Router later, this is the thing to revisit.

## Lecture 3.5 — One footnote worth fixing while you're in `pom.xml`

There's no `<properties>` block in `pom.xml` at all, which means no explicit `<java.version>`. Your README tells contributors "Java 21+," but Spring Boot 3.5's parent POM defaults to Java 17 when nothing overrides it. Locally this hasn't bitten you — your installed JDK just compiles at whatever the effective target ends up being. But some deployment platforms detect the Java version from this exact property to pick a buildpack, and an unstated version is one more thing that can silently drift between your machine and the build server.

### 🎯 Try it yourself

Add to `pom.xml`, right after `</parent>`:

```xml
<properties>
    <java.version>21</java.version>
</properties>
```

Rebuild (`mvn clean package`) and confirm it still compiles.

### ✅ Checkpoint

`grep java.version pom.xml` returns a match. This one line removes a whole class of "works on my machine, fails on the build server" surprises.

---

**Next:** [Section 4 — Security Hardening →](04-security-hardening.md)
