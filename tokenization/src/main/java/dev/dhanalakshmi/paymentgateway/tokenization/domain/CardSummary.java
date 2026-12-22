package dev.dhanalakshmi.paymentgateway.tokenization.domain;

public record CardSummary(CardNetwork network, String lastFour, int expiryMonth, int expiryYear) {
}
