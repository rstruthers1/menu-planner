« [Back to course overview](README.md)

# Section 4: Security Hardening

**Time:** ~15 min · **Prerequisite:** Section 3

## Lecture 4.1 — Reading your own `SecurityConfig` like an attacker would

Open `src/main/java/com/menuplanner/security/SecurityConfig.java`:

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/api/auth/**", "/error").permitAll()
        .requestMatchers(HttpMethod.POST, "/api/ingredients/global").hasRole("ADMIN")
        .requestMatchers(HttpMethod.POST, "/api/cookbooks/global").hasRole("ADMIN")
        .anyRequest().authenticated()
)
```

`/api/auth/**` is `permitAll()` — meaning `/api/auth/login`, `/api/auth/register`, and `/api/auth/me` are all reachable with no token. Login *has* to be open (you can't authenticate to get a token without an unauthenticated login endpoint — that's not a bug, it's how JWT login works everywhere). But **registration being open too** means the moment this app is reachable on the internet, anyone who finds the URL can create their own household and account. There's currently no `ALLOW_REGISTRATION` flag anywhere in the code — grep confirms it:

```bash
grep -rn "ALLOW_REGISTRATION\|allowRegistration" src/main
# (no matches)
```

This matches what you'd decided earlier but hadn't yet built: registration should be locked behind an environment flag, defaulting to *disabled*, until the real household-invite flow exists. Right now it's simply open.

## Lecture 4.2 — Building the flag

### 🎯 Try it yourself

1. In `application.yaml`, add:
   ```yaml
   app:
     allow-registration: ${ALLOW_REGISTRATION:false}
   ```
2. Find your registration endpoint (likely `AuthController.register(...)`). Inject the value and check it before creating an account:
   ```java
   @Value("${app.allow-registration}")
   private boolean allowRegistration;

   @PostMapping("/register")
   public ResponseEntity<?> register(@RequestBody RegisterRequest req) {
       if (!allowRegistration) {
           throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Registration is currently disabled");
       }
       // ... existing logic
   }
   ```
3. Locally, nothing changes — the default is `false`, so if registration currently works in your local dev flow, you'll need `ALLOW_REGISTRATION=true` in your local environment (or a `.env`-equivalent for dev) to keep testing it. That's the intended trade — dev stays opt-in explicit, production defaults closed.

### ✅ Checkpoint

With the flag unset, `POST /api/auth/register` should return `403 Forbidden`. With `ALLOW_REGISTRATION=true` set, it should work exactly as before. This is also your escape hatch for onboarding Joe later — flip it on briefly, have him register, flip it back off.

## Lecture 4.3 — Why `csrf.disable()` is *correct* here, not a shortcut

The same config file disables CSRF protection entirely. Worth understanding why that's not a corner cut: CSRF attacks exploit browsers automatically attaching **cookies** to cross-site requests. This app uses `SessionCreationPolicy.STATELESS` and a Bearer token stored in `localStorage`, sent via an explicit `Authorization` header your frontend code sets deliberately — a malicious site can't make the browser attach that header on its own the way it can with cookies. No cookie-based session, no CSRF vector, so disabling CSRF protection here isn't skipping a safeguard — the thing it protects against doesn't apply to this auth model.

(The trade-off you *did* accept by choosing localStorage over an httpOnly cookie is XSS exposure — if an attacker ever gets script execution in your frontend, they can read the token. That's a real risk in general, but out of scope for "ready to deploy": it's an architectural choice made earlier, not a pre-launch gap.)

## Lecture 4.4 — CORS: the config you *don't* need to write

Because Section 3 made this a single-origin deployment (Spring serves the React build itself), there's no cross-origin request happening in production at all — the browser loads `index.html` from the same host it calls `/api` on. If you ever see a tutorial insisting you need a `CorsConfigurationSource` bean, that's solving a problem specific to the two-host architecture you deliberately avoided. Nothing to add here.

## Lecture 4.5 — The password story, and why it's already handled correctly

`AppUser.java` stores `passwordHash` (not a raw password), and `SecurityConfig` registers a `BCryptPasswordEncoder` bean. That's the right pattern — BCrypt is deliberately slow, which is what you want for password hashing (it makes brute-forcing a stolen hash database expensive). Combined with your plan to create your own account via a direct SQL `INSERT` rather than committing a real hash to the repo, there's genuinely nothing to fix in this area. Worth naming explicitly so you don't second-guess it later: **this part is already deploy-ready.**

### ✅ Checkpoint for this section

You should now be able to say yes to all three:
- [ ] `POST /api/auth/register` returns 403 with no `ALLOW_REGISTRATION` env var set
- [ ] `JWT_SECRET` is set to a real generated value wherever you deploy (from Section 1)
- [ ] No `CorsConfigurationSource` or `@CrossOrigin` needed — confirm none exists (`grep -rn "CrossOrigin\|CorsConfiguration" src/main`)

---

**Next:** [Section 5 — Choosing & Configuring a Host →](05-choosing-and-configuring-a-host.md)
