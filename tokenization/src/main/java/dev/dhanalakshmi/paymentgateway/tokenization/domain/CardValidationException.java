package dev.dhanalakshmi.paymentgateway.tokenization.domain;

public class CardValidationException extends RuntimeException {

    public CardValidationException(String message) {
        super(message);
    }
}
