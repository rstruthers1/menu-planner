« [Back to course overview](README.md)

# Section 4: Security Hardening

**Time:** ~60 min, and you can stop after any lecture · **Prerequisite:** Section 3

## Lecture 4.1 — Reading your own `SecurityConfig` like an attacker would

Open `src/main/java/com/menuplanner/security/SecurityConfig.java`:

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/", "/index.html", "/assets/**", "/*.png",
                "/favicon.ico", "/site.webmanifest").permitAll()
        .requestMatchers("/api/auth/**", "/error",
                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
        .requestMatchers(HttpMethod.POST, "/api/ingredients/global").hasRole("ADMIN")
        .requestMatchers(HttpMethod.POST, "/api/cookbooks/global").hasRole("ADMIN")
        .anyRequest().authenticated()
)
```

The first rule is the one you added in Section 3, and it opens only the screens. `/api/auth/**` is `permitAll()` too — meaning `/api/auth/login`, `/api/auth/register`, and `/api/auth/me` are all reachable with no token. Login *has* to be open (you can't authenticate to get a token without an unauthenticated login endpoint — that's not a bug, it's how JWT login works everywhere). But **registration being open too** means the moment this app is reachable on the internet, anyone who finds the URL can create an account. Worse, `register()` puts every new account in the **first household in the database, which is yours**, so a stranger could see and change your meals and recipes. There's currently no `ALLOW_REGISTRATION` flag anywhere in the code — grep confirms it:

```bash
grep -rn "ALLOW_REGISTRATION\|allowRegistration" src/main
# (no matches)
```

**The goal:** only you and Joe can log in. Anyone else will come in by invitation, once that feature exists. That takes five things:

1. The server refuses new accounts (Lecture 4.2).
2. The login screen doesn't offer sign-up (Lecture 4.3).
3. Nobody can keep guessing passwords (Lecture 4.4).
4. Passwords have to be strong (Lecture 4.5).
5. You set up your account and Joe's directly in the live database (Lecture 5.4).

## Lecture 4.2 — Turn off sign-up on the server

This is the part that actually keeps people out. Hiding the button isn't enough, because anyone can send a request without using your login screen.

### 🎯 Try it yourself

1. At the end of `src/main/resources/application.yaml`, add:

```yaml
app:
  allow-registration: ${ALLOW_REGISTRATION:false}
```

   `app` starts at the left edge, like `spring`. The `:false` means sign-up is off unless someone deliberately turns it on.

2. In `AuthController.java`, add this import with the other `org.springframework` ones:

```java
import org.springframework.beans.factory.annotation.Value;
```

3. Find this line:

```java
    private final JwtUtil jwtUtil;
```

   Just **below** it, add:

```java

    @Value("${app.allow-registration:false}")
    private boolean allowRegistration;
```

4. Find this line:

```java
    public Map<String, Object> register(@RequestBody RegisterRequest req) {
```

   Just **below** it, add:

```java
        if (!allowRegistration) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sign-up is turned off");
        }
```

5. Add a test, so this can't quietly come undone. Create `src/test/java/com/menuplanner/controller/AuthControllerTest.java`:

```java
package com.menuplanner.controller;

import com.menuplanner.controller.AuthController.RegisterRequest;
import com.menuplanner.domain.Household;
import com.menuplanner.repository.AppUserRepository;
import com.menuplanner.repository.HouseholdRepository;
import com.menuplanner.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    private static final RegisterRequest STRANGER =
            new RegisterRequest("Stranger", "stranger@example.com", "Purple7KettleBarn");

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);
    private final AuthController controller = new AuthController(
            users, households, mock(PasswordEncoder.class), mock(AuthenticationManager.class), jwtUtil);

    @Test
    void refusesNewAccountsByDefault() {
        assertThatThrownBy(() -> controller.register(STRANGER))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(users, never()).save(any());
    }

    @Test
    void allowsNewAccountsWhenTurnedOn() {
        ReflectionTestUtils.setField(controller, "allowRegistration", true);
        Household household = new Household();
        household.setName("Struthers");
        when(households.findAll()).thenReturn(List.of(household));
        when(jwtUtil.generateToken("stranger@example.com")).thenReturn("token");

        assertThat(controller.register(STRANGER)).containsEntry("token", "token");
        verify(users).save(any());
    }
}
```

6. Keep the live site's error messages short. At the very top of `src/main/resources/application-prod.yaml`, above `spring:`, add:

```yaml
server:
  error:
    include-stacktrace: never

```

   A stack trace shows how your code is put together, which strangers don't need to see. The live site already leaves it out, and this makes sure it stays that way. You'll still see full errors in your own logs.

### ✅ Checkpoint

- `mvn test` passes.
- Restart the backend. You can still log in as usual.
- In Git Bash, try to sign up the way a stranger would. The first line of the reply should include `403`:

```bash
curl -i -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d '{"name":"Stranger","email":"stranger@example.com","password":"Purple7KettleBarn"}'
```

> **You'll also see a long stack trace here. That's normal on your computer.** It comes from Spring Boot DevTools, which shows extra detail while you're coding. DevTools isn't part of the version you deploy, so the live site sends only a short message.

## Lecture 4.3 — Hide sign-up on the login screen

The login screen has a "New here? Create an account" link. The server now refuses it, so the link would only lead to an error. This version of the screen has sign-in and nothing else.

### 🎯 Try it yourself

Replace everything in `frontend/src/components/Login.jsx` with:

```jsx
import { useState } from 'react';
import {
    Box, Button, FormControl, FormLabel, Heading, Input, Text, VStack,
} from '@chakra-ui/react';

function Login({ onLogin }) {
    const [form, setForm] = useState({ email: '', password: '' });
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    const handleChange = e => setForm(f => ({ ...f, [e.target.name]: e.target.value }));

    const handleSubmit = async e => {
        e.preventDefault();
        setError('');
        setLoading(true);
        try {
            const r = await fetch('/api/auth/login', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(form),
            });
            if (!r.ok) {
                const problem = await r.json().catch(() => ({}));
                setError(problem.message || 'Something went wrong');
                return;
            }
            const data = await r.json();
            onLogin(data.token, { name: data.name, householdName: data.householdName });
        } catch {
            setError('Could not connect to server');
        } finally {
            setLoading(false);
        }
    };

    return (
        <Box maxW="360px" mx="auto" mt={16} p={8} borderWidth="1px" borderRadius="lg" shadow="sm">
            <Heading size="md" mb={6}>Sign in</Heading>
            <form onSubmit={handleSubmit}>
                <VStack spacing={4}>
                    <FormControl isRequired>
                        <FormLabel>Email</FormLabel>
                        <Input name="email" type="email" value={form.email} onChange={handleChange} autoFocus />
                    </FormControl>
                    <FormControl isRequired>
                        <FormLabel>Password</FormLabel>
                        <Input name="password" type="password" value={form.password} onChange={handleChange} />
                    </FormControl>
                    {error && <Text color="red.500" fontSize="sm" alignSelf="flex-start">{error}</Text>}
                    <Button type="submit" colorScheme="green" width="full" isLoading={loading}>
                        Sign in
                    </Button>
                </VStack>
            </form>
        </Box>
    );
}

export default Login;
```

It also shows error messages as plain sentences. The old screen showed the server's whole raw reply.

What's gone: the `mode` switch between signing in and signing up, the Name box, and the link at the bottom. When you build invitations, the old sign-up form is still in git history if you want to borrow from it.

### ✅ Checkpoint

Log out. The login screen shows only Email, Password and **Sign in**, with no way to create an account. Then log back in to make sure that still works.

## Lecture 4.4 — Limit password tries

Right now someone could let a computer guess passwords all night. After this, each email gets **5 tries every 15 minutes**.

### 🎯 Try it yourself

1. Create `src/main/java/com/menuplanner/security/LoginAttempts.java`:

```java
package com.menuplanner.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** Allows each email a few login tries, then makes it wait. */
@Component
public class LoginAttempts {

    static final int MAX_TRIES = 5;
    static final Duration WAIT = Duration.ofMinutes(15);
    private static final int MAX_EMAILS = 10_000;

    private record Tries(int count, Instant startedAt) {}

    private final Clock clock;

    // Forgets the oldest email when full, so made-up emails can't use up the server's memory
    private final Map<String, Tries> triesByEmail = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Tries> eldest) {
            return size() > MAX_EMAILS;
        }
    };

    public LoginAttempts() {
        this(Clock.systemUTC());
    }

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    /** Counts one try. Returns false if this email has used up its tries. */
    public synchronized boolean allowTry(String email) {
        Instant now = clock.instant();
        Tries tries = triesByEmail.get(key(email));
        if (tries == null || !now.isBefore(tries.startedAt().plus(WAIT))) {
            tries = new Tries(0, now);
        }
        if (tries.count() >= MAX_TRIES) return false;
        triesByEmail.put(key(email), new Tries(tries.count() + 1, tries.startedAt()));
        return true;
    }

    /** Call after a successful login, so earlier typos don't count. */
    public synchronized void clear(String email) {
        triesByEmail.remove(key(email));
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
```

2. In `AuthController.java`, add these imports:

```java
import com.menuplanner.security.LoginAttempts;
import org.springframework.security.authentication.BadCredentialsException;
```

3. Replace the constructor, and the `jwtUtil` line above it, so the class is given a `LoginAttempts`. Find everything from `private final JwtUtil jwtUtil;` to the constructor's closing `}`, and replace it with:

```java
    private final JwtUtil jwtUtil;
    private final LoginAttempts loginAttempts;

    @Value("${app.allow-registration:false}")
    private boolean allowRegistration;

    public AuthController(AppUserRepository userRepository,
                          HouseholdRepository householdRepository,
                          PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager,
                          JwtUtil jwtUtil,
                          LoginAttempts loginAttempts) {
        this.userRepository = userRepository;
        this.householdRepository = householdRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.loginAttempts = loginAttempts;
    }
```

4. In `login()`, find these lines:

```java
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email(), req.password())
        );
```

   Replace them with:

```java
        if (!loginAttempts.allowTry(req.email())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many tries. Wait 15 minutes, then try again.");
        }
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.email(), req.password())
            );
        } catch (BadCredentialsException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
        }
        loginAttempts.clear(req.email());
```

   The message never says *which* part was wrong. Otherwise a stranger could find out which emails have accounts.

5. In `AuthControllerTest.java`, find this line:

```java
            users, households, mock(PasswordEncoder.class), mock(AuthenticationManager.class), jwtUtil);
```

   Replace it with:

```java
            users, households, mock(PasswordEncoder.class), mock(AuthenticationManager.class), jwtUtil,
            new LoginAttempts());
```

   Add the import `com.menuplanner.security.LoginAttempts` (IntelliJ offers it with Alt+Enter).

6. Create `src/test/java/com/menuplanner/security/LoginAttemptsTest.java`:

```java
package com.menuplanner.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginAttemptsTest {

    private static final String EMAIL = "rachel@example.com";
    private static final Instant START = Instant.parse("2026-12-30T12:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @Test
    void refusesTheSixthTry() {
        timeIs(START);
        useAllTries();

        assertThat(attempts.allowTry(EMAIL)).isFalse();
        assertThat(attempts.allowTry(" RACHEL@example.com ")).isFalse();
    }

    @Test
    void allowsTriesAgainAfterTheWait() {
        timeIs(START);
        useAllTries();

        timeIs(START.plus(LoginAttempts.WAIT).minusSeconds(1));
        assertThat(attempts.allowTry(EMAIL)).isFalse();
        timeIs(START.plus(LoginAttempts.WAIT));
        assertThat(attempts.allowTry(EMAIL)).isTrue();
    }

    @Test
    void startsOverAfterASuccessfulLogin() {
        timeIs(START);
        useAllTries();
        attempts.clear(EMAIL);

        assertThat(attempts.allowTry(EMAIL)).isTrue();
    }

    @Test
    void doesNotBlockOtherPeople() {
        timeIs(START);
        useAllTries();

        assertThat(attempts.allowTry("joe@example.com")).isTrue();
    }

    private void timeIs(Instant now) {
        when(clock.instant()).thenReturn(now);
    }

    private void useAllTries() {
        for (int i = 0; i < LoginAttempts.MAX_TRIES; i++) {
            assertThat(attempts.allowTry(EMAIL)).isTrue();
        }
    }
}
```

   The test uses a fake clock, so it can skip ahead 15 minutes instantly.

### ✅ Checkpoint

- `mvn test` passes.
- Restart the backend, log out, and type a wrong password 5 times. You should see "Wrong email or password." each time. The 6th time should say "Too many tries", even with the right password.
- Restart the backend again. That clears the count, so you can log in.

**Good to know:** someone who knows your email could use up your tries on purpose and make you wait. If you're already logged in, you stay logged in. For two people, that's a fair trade for stopping guesses.

## Lecture 4.5 — Password rules

The rules: **at least 8 characters, with an uppercase letter, a lowercase letter and a number, and not containing your name or email.** Eight is the minimum, and longer is stronger. Use a password you don't use anywhere else. Your password manager can make one up for you, or a few random words with a number are strong and easy to type.

### 🎯 Try it yourself

1. Create `src/main/java/com/menuplanner/security/PasswordRules.java`:

```java
package com.menuplanner.security;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class PasswordRules {

    private static final int MIN_LENGTH = 8;
    private static final int MAX_BYTES = 72; // BCrypt can't use more than this

    private PasswordRules() {}

    /** Returns what's wrong with the password, or empty if it's fine. */
    public static Optional<String> problemWith(String password, String name, String email) {
        if (password == null || password.length() < MIN_LENGTH) {
            return Optional.of("Use at least " + MIN_LENGTH + " characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.of("That password is too long. Use " + MAX_BYTES + " characters or fewer.");
        }
        if (password.chars().noneMatch(Character::isUpperCase)) return Optional.of("Include an uppercase letter.");
        if (password.chars().noneMatch(Character::isLowerCase)) return Optional.of("Include a lowercase letter.");
        if (password.chars().noneMatch(Character::isDigit)) return Optional.of("Include a number.");
        String emailName = email == null ? null : email.split("@", 2)[0];
        if (contains(password, name) || contains(password, emailName)) {
            return Optional.of("Don't include your name or email.");
        }
        return Optional.empty();
    }

    private static boolean contains(String password, String part) {
        return part != null && part.trim().length() >= 3
                && password.toLowerCase().contains(part.trim().toLowerCase());
    }
}
```

2. In `AuthController.java`, add the import:

```java
import com.menuplanner.security.PasswordRules;
```

3. In `register()`, find this line:

```java
        if (userRepository.findByEmail(req.email()).isPresent()) {
```

   Just **above** it, add:

```java
        PasswordRules.problemWith(req.password(), req.name(), req.email()).ifPresent(problem -> {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problem);
        });
```

   Sign-up is off for now, but when you build invitations, the rules will already be there.

4. Create `src/test/java/com/menuplanner/security/PasswordRulesTest.java`:

```java
package com.menuplanner.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordRulesTest {

    @Test
    void acceptsAStrongPassword() {
        assertThat(PasswordRules.problemWith("Purple7KettleBarn", "Rachel", "rs@example.com")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "Purpl7e,             at least 8 characters",
            "purple7kettlebarn,   uppercase",
            "PURPLE7KETTLEBARN,   lowercase",
            "PurpleKettleBarn,    number",
            "Purple7RACHELBarn,   name or email",
            "Purple7Cookie99Barn, name or email"
    })
    void explainsWhatIsWrong(String password, String expected) {
        assertThat(PasswordRules.problemWith(password, "Rachel", "cookie99@example.com"))
                .hasValueSatisfying(problem -> assertThat(problem).contains(expected));
    }

    @Test
    void rejectsPasswordsTooLongForBCrypt() {
        assertThat(PasswordRules.problemWith("Aa1".repeat(25), "Rachel", "rs@example.com"))
                .hasValueSatisfying(problem -> assertThat(problem).contains("too long"));
    }
}
```

5. Make the password tool. You'll use it to set up both accounts in Lecture 5.4, and to reset a forgotten password in Lecture 7.5. Create `src/test/java/com/menuplanner/security/MakePasswordHash.java`:

```java
package com.menuplanner.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.Scanner;

/** Run this by hand to turn a password into a hash for the database. It saves nothing. */
public class MakePasswordHash {

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        System.out.print("Name: ");
        String name = in.nextLine();
        System.out.print("Email: ");
        String email = in.nextLine();
        System.out.print("New password (it will show on screen): ");
        String password = in.nextLine();

        Optional<String> problem = PasswordRules.problemWith(password, name, email);
        if (problem.isPresent()) {
            System.out.println("Not strong enough: " + problem.get());
        } else {
            System.out.println("Hash: " + new BCryptPasswordEncoder().encode(password));
        }
    }
}
```

   It lives with the tests so that it's never part of the live app.

### ✅ Checkpoint

- `mvn test` passes.
- Open `MakePasswordHash` and click the green arrow beside `main`. Try a weak password and it tells you what to fix. Try a made-up strong one and it prints a hash starting with `$2a$`.
- You can still log in on your own computer with your old password. The rules only apply to new ones.

## Lecture 4.6 — Why `csrf.disable()` is *correct* here, not a shortcut

The same config file disables CSRF protection entirely. Worth understanding why that's not a corner cut: CSRF attacks exploit browsers automatically attaching **cookies** to cross-site requests. This app uses `SessionCreationPolicy.STATELESS` and a Bearer token stored in `localStorage`, sent via an explicit `Authorization` header your frontend code sets deliberately — a malicious site can't make the browser attach that header on its own the way it can with cookies. No cookie-based session, no CSRF vector, so disabling CSRF protection here isn't skipping a safeguard — the thing it protects against doesn't apply to this auth model.

(The trade-off you *did* accept by choosing localStorage over an httpOnly cookie is XSS exposure — if an attacker ever gets script execution in your frontend, they can read the token. That's a real risk in general, but out of scope for "ready to deploy": it's an architectural choice made earlier, not a pre-launch gap.)

## Lecture 4.7 — CORS: the config you *don't* need to write

Because Section 3 made this a single-origin deployment (Spring serves the React build itself), there's no cross-origin request happening in production at all — the browser loads `index.html` from the same host it calls `/api` on. If you ever see a tutorial insisting you need a `CorsConfigurationSource` bean, that's solving a problem specific to the two-host architecture you deliberately avoided. Nothing to add here.

## Lecture 4.8 — The password story, and why it's already handled correctly

`AppUser.java` stores `passwordHash` (not a raw password), and `SecurityConfig` registers a `BCryptPasswordEncoder` bean. That's the right pattern — BCrypt is deliberately slow, which is what you want for password hashing (it makes brute-forcing a stolen hash database expensive). You'll also add the accounts directly in the live database, so no real hash is ever committed. With the limits from Lectures 4.4 and 4.5, this part is ready to deploy.

### ✅ Checkpoint for this section

You should now be able to say yes to all six:
- [ ] `POST /api/auth/register` returns 403 with no `ALLOW_REGISTRATION` env var set
- [ ] The login screen has no way to create an account
- [ ] The sixth wrong password in a row is refused with "Too many tries"
- [ ] Weak passwords are refused by the password tool
- [ ] `JWT_SECRET` is set to a real generated value wherever you deploy (from Section 1)
- [ ] No `CorsConfigurationSource` or `@CrossOrigin` needed — confirm none exists (`grep -rn "CrossOrigin\|CorsConfiguration" src/main`)

---

**Next:** [Section 5 — Choosing & Configuring a Host →](05-choosing-and-configuring-a-host.md)
