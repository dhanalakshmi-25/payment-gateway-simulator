package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import dev.dhanalakshmi.paymentgateway.tokenization.crypto.PayloadCipher;

import java.time.Instant;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public class CardTokenizationService {

    private static final long TOKEN_TTL_MINUTES = 15;

    private final BinLookup binLookup;
    private final PayloadCipher payloadCipher;
    private final CardTokenRepository repository;

    public CardTokenizationService(BinLookup binLookup, PayloadCipher payloadCipher, CardTokenRepository repository) {
        this.binLookup = binLookup;
        this.payloadCipher = payloadCipher;
        this.repository = repository;
    }

    public record TokenizationResult(UUID tokenId, CardSummary summary) {
    }

    public record RawCard(String pan, int expiryMonth, int expiryYear) {
    }

    public TokenizationResult tokenize(CardDetails details) {
        String pan = details.pan();
        if (pan == null || pan.length() < 12 || pan.length() > 19) {
            throw new CardValidationException("card number length is invalid");
        }
        if (!LuhnValidator.isValid(pan)) {
            throw new CardValidationException("card number fails the Luhn check");
        }

        CardNetwork network = binLookup.lookup(pan);
        if (network == CardNetwork.UNKNOWN) {
            throw new CardValidationException("card network could not be determined from BIN");
        }

        YearMonth expiry = YearMonth.of(details.expiryYear(), details.expiryMonth());
        if (expiry.isBefore(YearMonth.now())) {
            throw new CardValidationException("card has expired");
        }

        int expectedCvvLength = network == CardNetwork.AMEX ? 4 : 3;
        String cvv = details.cvv();
        if (cvv == null || cvv.length() != expectedCvvLength || !cvv.chars().allMatch(Character::isDigit)) {
            throw new CardValidationException("cvv is not valid for " + network);
        }

        String lastFour = pan.substring(pan.length() - 4);
        CardSummary summary = new CardSummary(network, lastFour, details.expiryMonth(), details.expiryYear());

        String payload = pan + "|" + details.expiryMonth() + "|" + details.expiryYear();
        byte[] encryptedPayload = payloadCipher.encrypt(payload);

        Instant expiresAt = Instant.now().plus(TOKEN_TTL_MINUTES, ChronoUnit.MINUTES);
        CardToken token = CardToken.issue(encryptedPayload, summary, expiresAt);
        repository.save(token);

        return new TokenizationResult(token.id(), summary);
    }

    public RawCard detokenize(UUID tokenId) {
        CardToken claimed = repository.claim(tokenId)
                .orElseThrow(() -> new CardTokenInvalidException(tokenId));

        String payload = payloadCipher.decrypt(claimed.encryptedPayload());
        String[] parts = payload.split("\\|");
        return new RawCard(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }
}
