package me.roton.zerotick.wallet;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "wallets")
public class Wallet {
    @Id
    private Long userId;

    private BigDecimal deposit;
    private BigDecimal reserved = BigDecimal.ZERO;
    private BigDecimal selfDeposited = BigDecimal.ZERO;

    @Version
    private Long version;

    protected Wallet() {}

    public Wallet(Long userId, BigDecimal deposit) {
        this.userId = userId;
        this.deposit = deposit;
    }

    public Long getUserId() {
        return userId;
    }

    public BigDecimal getDeposit() {
        return deposit;
    }

    public BigDecimal getReserved() {
        return reserved;
    }

    public BigDecimal getSelfDeposited() {
        return selfDeposited;
    }

    public Long getVersion() {
        return version;
    }
}
