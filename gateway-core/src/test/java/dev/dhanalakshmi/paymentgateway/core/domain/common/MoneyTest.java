package dev.dhanalakshmi.paymentgateway.core.domain.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void addsAmountsInTheSameCurrency() {
        Money a = Money.of(new BigDecimal("100.50"), "INR");
        Money b = Money.of(new BigDecimal("50.25"), "INR");

        assertThat(a.add(b)).isEqualTo(Money.of(new BigDecimal("150.75"), "INR"));
    }

    @Test
    void rejectsArithmeticAcrossCurrencies() {
        Money inr = Money.of(BigDecimal.TEN, "INR");
        Money usd = Money.of(BigDecimal.TEN, "USD");

        assertThatThrownBy(() -> inr.add(usd)).isInstanceOf(CurrencyMismatchException.class);
    }

    @Test
    void rejectsMoreThanTwoDecimalPlaces() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("10.555"), "INR"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zeroAndNegativeAreDetectedCorrectly() {
        assertThat(Money.zero("INR").isZero()).isTrue();
        assertThat(Money.of(new BigDecimal("-5.00"), "INR").isNegative()).isTrue();
    }
}
