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