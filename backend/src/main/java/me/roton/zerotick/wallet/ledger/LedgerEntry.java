package me.roton.zerotick.wallet.ledger;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "wallet_ledger")
public class LedgerEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    private Long lotId;

    @Enumerated(EnumType.STRING)
    private LedgerType type;

    @Enumerated(EnumType.STRING)
    private DepositSource depositSource;

    private BigDecimal amount;

    private Instant createdAt = Instant.now();

    protected LedgerEntry() {}

    private LedgerEntry(Long userId, Long lotId, LedgerType type, DepositSource depositSource, BigDecimal amount) {
        this.userId = userId;
        this.lotId = lotId;
        this.type = type;
        this.depositSource = depositSource;
        this.amount = amount;
    }

    public static LedgerEntry deposit(Long userId, DepositSource source, BigDecimal amount) {
        return new LedgerEntry(userId, null, LedgerType.DEPOSIT, source, amount);
    }

    public static LedgerEntry reserve(Long userId, Long lotId, BigDecimal amount) {
        return new LedgerEntry(userId, lotId, LedgerType.RESERVE, null, amount);
    }

    public static LedgerEntry release(Long userId, Long lotId, BigDecimal amount) {
        return new LedgerEntry(userId, lotId, LedgerType.RELEASE, null, amount);
    }

    public static LedgerEntry capture(Long userId, Long lotId, BigDecimal amount) {
        return new LedgerEntry(userId, lotId, LedgerType.CAPTURE, null, amount);
    }

    public Long getLotId() {
        return lotId;
    }

    public LedgerType getType() {
        return type;
    }

    public DepositSource getDepositSource() {
        return depositSource;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
