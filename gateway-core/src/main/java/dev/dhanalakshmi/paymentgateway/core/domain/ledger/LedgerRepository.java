package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

import java.util.List;

public interface LedgerRepository {

    void postAll(List<LedgerEntry> entries);

    Money balanceOf(LedgerAccountId accountId);

    List<LedgerEntry> findByAccountId(LedgerAccountId accountId);

    List<LedgerEntry> findAll();
}
