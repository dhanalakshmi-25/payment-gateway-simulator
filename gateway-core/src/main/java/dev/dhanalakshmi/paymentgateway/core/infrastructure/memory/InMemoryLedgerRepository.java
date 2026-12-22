package dev.dhanalakshmi.paymentgateway.core.infrastructure.memory;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.EntryDirection;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.LedgerAccountId;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.LedgerEntry;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.LedgerRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

public class InMemoryLedgerRepository implements LedgerRepository {

    private final ConcurrentLinkedQueue<LedgerEntry> entries = new ConcurrentLinkedQueue<>();

    @Override
    public void postAll(List<LedgerEntry> newEntries) {
        entries.addAll(newEntries);
    }

    @Override
    public Money balanceOf(LedgerAccountId accountId) {
        List<LedgerEntry> accountEntries = findByAccountId(accountId);
        String currency = accountEntries.isEmpty() ? "INR" : accountEntries.get(0).amount().currency();
        Money balance = Money.zero(currency);

        for (LedgerEntry entry : accountEntries) {
            balance = entry.direction() == EntryDirection.CREDIT
                    ? balance.add(entry.amount())
                    : balance.subtract(entry.amount());
        }

        return balance;
    }

    @Override
    public List<LedgerEntry> findByAccountId(LedgerAccountId accountId) {
        return entries.stream()
                .filter(entry -> entry.accountId().equals(accountId))
                .collect(Collectors.toList());
    }

    @Override
    public List<LedgerEntry> findAll() {
        return new ArrayList<>(entries);
    }
}
