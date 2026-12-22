package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import java.util.Optional;
import java.util.UUID;

public interface CardTokenRepository {

    void save(CardToken token);

    /**
     * Atomically marks the token used and returns it, but only if it was unused and unexpired.
     * Two concurrent callers racing on the same token id: exactly one gets a result back.
     */
    Optional<CardToken> claim(UUID tokenId);
}
