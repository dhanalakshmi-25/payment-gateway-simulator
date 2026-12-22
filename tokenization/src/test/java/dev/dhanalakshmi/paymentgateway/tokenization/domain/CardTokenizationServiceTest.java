package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import dev.dhanalakshmi.paymentgateway.tokenization.crypto.PayloadCipher;
import dev.dhanalakshmi.paymentgateway.tokenization.infrastructure.InMemoryCardTokenRepository;
import dev.dhanalakshmi.paymentgateway.tokenization.infrastructure.StaticBinLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.Year;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CardTokenizationServiceTest {

    private InMemoryCardTokenRepository repository;
    private CardTokenizationService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryCardTokenRepository();
        service = new CardTokenizationService(new StaticBinLookup(), new PayloadCipher(PayloadCipher.generateKey()), repository);
    }

    private CardDetails validVisaCard() {
        return new CardDetails("4111111111111111", 12, Year.now().getValue() + 2, "123");
    }

    @Test
    void tokenizeReturnsAMaskedSummaryNeverTheRawPan() {
        CardTokenizationService.TokenizationResult result = service.tokenize(validVisaCard());

        assertThat(result.summary().network()).isEqualTo(CardNetwork.VISA);
        assertThat(result.summary().lastFour()).isEqualTo("1111");
        assertThat(result.tokenId()).isNotNull();
    }

    @Test
    void detokenizeReturnsExactlyWhatWasTokenized() {
        CardTokenizationService.TokenizationResult result = service.tokenize(validVisaCard());

        CardTokenizationService.RawCard raw = service.detokenize(result.tokenId());

        assertThat(raw.pan()).isEqualTo("4111111111111111");
        assertThat(raw.expiryMonth()).isEqualTo(12);
    }

    @Test
    void aTokenCannotBeUsedTwice() {
        CardTokenizationService.TokenizationResult result = service.tokenize(validVisaCard());

        service.detokenize(result.tokenId());

        assertThatThrownBy(() -> service.detokenize(result.tokenId())).isInstanceOf(CardTokenInvalidException.class);
    }

    @Test
    void detokenizeRejectsAnUnknownToken() {
        assertThatThrownBy(() -> service.detokenize(UUID.randomUUID())).isInstanceOf(CardTokenInvalidException.class);
    }

    @Test
    void detokenizeRejectsAnExpiredToken() {
        CardToken expired = CardToken.issue(
                new PayloadCipher(PayloadCipher.generateKey()).encrypt("4111111111111111|12|2030"),
                new CardSummary(CardNetwork.VISA, "1111", 12, 2030),
                Instant.now().minusSeconds(1));
        repository.save(expired);

        assertThatThrownBy(() -> service.detokenize(expired.id())).isInstanceOf(CardTokenInvalidException.class);
    }

    @Test
    void rejectsACardThatFailsTheLuhnCheck() {
        CardDetails badCard = new CardDetails("4111111111111112", 12, Year.now().getValue() + 2, "123");

        assertThatThrownBy(() -> service.tokenize(badCard)).isInstanceOf(CardValidationException.class);
    }

    @Test
    void rejectsAnUnrecognizedBin() {
        CardDetails unknownBin = new CardDetails("999999999999", 12, Year.now().getValue() + 2, "123");

        assertThatThrownBy(() -> service.tokenize(unknownBin)).isInstanceOf(CardValidationException.class);
    }

    @Test
    void rejectsAnExpiredCard() {
        CardDetails expiredCard = new CardDetails("4111111111111111", 1, Year.now().getValue() - 1, "123");

        assertThatThrownBy(() -> service.tokenize(expiredCard)).isInstanceOf(CardValidationException.class);
    }

    @Test
    void rejectsAWrongLengthCvvForTheNetwork() {
        CardDetails wrongCvv = new CardDetails("4111111111111111", 12, Year.now().getValue() + 2, "1234");

        assertThatThrownBy(() -> service.tokenize(wrongCvv)).isInstanceOf(CardValidationException.class);
    }

    @Test
    void acceptsAFourDigitCvvForAmex() {
        CardDetails amexCard = new CardDetails("378282246310005", 12, Year.now().getValue() + 2, "1234");

        CardTokenizationService.TokenizationResult result = service.tokenize(amexCard);

        assertThat(result.summary().network()).isEqualTo(CardNetwork.AMEX);
    }
}
