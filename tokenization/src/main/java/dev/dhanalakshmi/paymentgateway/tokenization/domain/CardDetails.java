package dev.dhanalakshmi.paymentgateway.tokenization.domain;

public record CardDetails(String pan, int expiryMonth, int expiryYear, String cvv) {
}
