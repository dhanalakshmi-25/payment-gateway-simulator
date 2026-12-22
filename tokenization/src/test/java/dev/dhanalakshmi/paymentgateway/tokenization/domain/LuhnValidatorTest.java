package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LuhnValidatorTest {

    @Test
    void acceptsAKnownValidTestCardNumber() {
        assertThat(LuhnValidator.isValid("4111111111111111")).isTrue();
    }

    @Test
    void rejectsASingleAlteredDigit() {
        assertThat(LuhnValidator.isValid("4111111111111112")).isFalse();
    }

    @Test
    void rejectsNonDigitInput() {
        assertThat(LuhnValidator.isValid("41111111abcd1111")).isFalse();
    }

    @Test
    void rejectsNullAndBlank() {
        assertThat(LuhnValidator.isValid(null)).isFalse();
        assertThat(LuhnValidator.isValid("  ")).isFalse();
    }
}
