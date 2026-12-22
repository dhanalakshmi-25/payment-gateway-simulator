package dev.dhanalakshmi.paymentgateway.tokenization.infrastructure;

import dev.dhanalakshmi.paymentgateway.tokenization.domain.CardNetwork;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StaticBinLookupTest {

    private final StaticBinLookup binLookup = new StaticBinLookup();

    @Test
    void identifiesVisaByLeadingFour() {
        assertThat(binLookup.lookup("4111111111111111")).isEqualTo(CardNetwork.VISA);
    }

    @Test
    void identifiesMastercardByFiftyFivePrefix() {
        assertThat(binLookup.lookup("5555555555554444")).isEqualTo(CardNetwork.MASTERCARD);
    }

    @Test
    void identifiesRupayByFiveZeroEightFiveHundredPrefix() {
        assertThat(binLookup.lookup("5085001234567890")).isEqualTo(CardNetwork.RUPAY);
    }

    @Test
    void identifiesAmexByThirtyFourPrefix() {
        assertThat(binLookup.lookup("340000123456789")).isEqualTo(CardNetwork.AMEX);
    }

    @Test
    void prefersTheMoreSpecificLongerPrefix() {
        assertThat(binLookup.lookup("4111119999999999")).isEqualTo(CardNetwork.VISA);
    }

    @Test
    void returnsUnknownForAnUnmappedPrefix() {
        assertThat(binLookup.lookup("9999999999999999")).isEqualTo(CardNetwork.UNKNOWN);
    }
}
