package me.roton.zerotick.bidding;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "bids")
public class Bid {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long lotId;
    private Long bidderId;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private BidSource source;

    private Instant createdAt = Instant.now();

    protected Bid() {}

    public Bid(Long lotId, Long bidderId, BigDecimal amount, BidSource source) {
        this.lotId = lotId;
        this.bidderId = bidderId;
        this.amount = amount;
        this.source = source;
    }

    public Long getId() {
        return id;
    }

    public Long getLotId() {
        return lotId;
    }

    public Long getBidderId() {
        return bidderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BidSource getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
