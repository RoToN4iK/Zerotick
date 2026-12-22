package me.roton.zerotick.wallet.view;

import me.roton.zerotick.wallet.ledger.DepositSource;
import me.roton.zerotick.wallet.ledger.LedgerEntry;
import me.roton.zerotick.wallet.ledger.LedgerType;

import java.math.BigDecimal;
import java.time.Instant;

public record LedgerEntryResponse(
    LedgerType type,
    DepositSource depositSource,
    BigDecimal amount,
    Long lotId,
    Instant createdAt
) {
     public static LedgerEntryResponse from(LedgerEntry e) {
         return new LedgerEntryResponse(e.getType(), e.getDepositSource(), e.getAmount(), e.getLotId(), e.getCreatedAt());
     }
}
