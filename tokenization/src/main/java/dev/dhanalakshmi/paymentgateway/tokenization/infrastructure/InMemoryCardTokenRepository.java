package dev.dhanalakshmi.paymentgateway.tokenization.infrastructure;

import dev.dhanalakshmi.paymentgateway.tokenization.domain.CardToken;
import dev.dhanalakshmi.paymentgateway.tokenization.domain.CardTokenRepository;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

public class InMemoryCardTokenRepository implements CardTokenRepository {

    private final Map<UUID, CardToken> store = new ConcurrentHashMap<>();

    @Override
    public void save(CardToken token) {
        store.put(token.id(), token);
    }

    @Override
    public Optional<CardToken> claim(UUID tokenId) {
        AtomicReference<CardToken> claimed = new AtomicReference<>();

        store.computeIfPresent(tokenId, (id, token) -> {
            if (token.used() || token.isExpired(Instant.now())) {
                return token;
            }
            CardToken usedToken = token.markUsed();
            claimed.set(usedToken);
            return usedToken;
        });

        return Optional.ofNullable(claimed.get());
    }
}
