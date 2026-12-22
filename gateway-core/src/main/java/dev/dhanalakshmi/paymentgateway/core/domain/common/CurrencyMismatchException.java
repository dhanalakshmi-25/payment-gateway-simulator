package dev.dhanalakshmi.paymentgateway.core.domain.common;

public class CurrencyMismatchException extends RuntimeException {

    public CurrencyMismatchException(String expected, String actual) {
        super("currency mismatch: expected " + expected + " but got " + actual);
    }
}
