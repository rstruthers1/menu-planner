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