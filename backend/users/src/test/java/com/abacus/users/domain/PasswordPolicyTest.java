package com.abacus.users.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsEightUnicodeCharactersWithinBcryptLimit() {
        assertThatCode(() -> PasswordPolicy.validate("é".repeat(8))).doesNotThrowAnyException();
        assertThatCode(() -> PasswordPolicy.validate("a".repeat(72))).doesNotThrowAnyException();
    }

    @Test
    void rejectsBlankShortAndTooManyUtf8Bytes() {
        for (String password : new String[]{" ".repeat(8), "short", "é".repeat(37), "😀".repeat(7)}) {
            assertThatThrownBy(() -> PasswordPolicy.validate(password))
                    .isInstanceOfSatisfying(UserException.class, exception -> {
                        assertThat(exception.code()).isEqualTo(UserError.VALIDATION_ERROR);
                        assertThat(exception.fieldErrors()).containsKey("password");
                    });
        }
    }
}
