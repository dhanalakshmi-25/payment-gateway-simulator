package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import java.util.UUID;

public class CardTokenInvalidException extends RuntimeException {

    public CardTokenInvalidException(UUID tokenId) {
        super("card token is missing, already used, or expired: " + tokenId);
    }
}
