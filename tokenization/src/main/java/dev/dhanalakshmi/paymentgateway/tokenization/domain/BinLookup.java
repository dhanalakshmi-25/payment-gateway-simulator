package dev.dhanalakshmi.paymentgateway.tokenization.domain;

public interface BinLookup {

    CardNetwork lookup(String pan);
}
