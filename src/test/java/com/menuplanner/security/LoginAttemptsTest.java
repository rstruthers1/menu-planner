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