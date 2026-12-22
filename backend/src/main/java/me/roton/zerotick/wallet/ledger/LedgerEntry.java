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

    private LedgerEntry(Long userId, LedgerType type, DepositSource depositSource, BigDecimal amount) {
        this.userId = userId;
        this.type = type;
        this.depositSource = depositSource;
        this.amount = amount;
    }

    public static LedgerEntry deposit(Long userId, DepositSource source, BigDecimal amount) {
        return new LedgerEntry(userId, LedgerType.DEPOSIT, source, amount);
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
