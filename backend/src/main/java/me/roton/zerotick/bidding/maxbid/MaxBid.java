package me.roton.zerotick.bidding.maxbid;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "max_bids")
public class MaxBid {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long lotId;
    private Long bidderId;
    private BigDecimal maxAmount;

    @Enumerated(EnumType.STRING)
    private MaxBidStatus status = MaxBidStatus.ACTIVE;

    private Instant createdAt = Instant.now();

    protected MaxBid() {
    }

    public MaxBid(Long lotId, Long bidderId, BigDecimal maxAmount) {
        this.lotId = lotId;
        this.bidderId = bidderId;
        this.maxAmount = maxAmount;
    }

    public void finish(MaxBidStatus status) {
        this.status = status;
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

    public BigDecimal getMaxAmount() {
        return maxAmount;
    }

    public MaxBidStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
