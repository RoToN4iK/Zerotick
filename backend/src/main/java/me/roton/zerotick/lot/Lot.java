package me.roton.zerotick.lot;

import jakarta.persistence.*;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.vehicle.Vehicle;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "lots")
public class Lot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Vehicle vehicle;

    private BigDecimal startingBid;
    private BigDecimal reservePrice;

    @Enumerated(EnumType.STRING)
    private LotStatus status = LotStatus.DRAFT;

    private BigDecimal currentBid;
    private Long leaderId;

    @Column(insertable = false, updatable = false)
    private BigDecimal price;

    @Version
    private Long version;

    private Instant createdAt = Instant.now();

    protected Lot() {}

    public Lot(Vehicle vehicle, BigDecimal startingBid, BigDecimal reservePrice) {
        this.vehicle = vehicle;
        setPrices(startingBid, reservePrice);
    }

    public void moveTo(LotStatus next) {
        if (!status.canMoveTo(next)) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.INVALID_LOT_STATUS, "Invalid lot status");
        }

        status = next;
    }

    public void changePrices(BigDecimal startingBid, BigDecimal reservePrice) {
        if (status != LotStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.INVALID_LOT_STATUS, "Prices can be changed only in draft");
        }

        setPrices(startingBid, reservePrice);
    }

    private void setPrices(BigDecimal startingBid, BigDecimal reservePrice) {
        if (reservePrice != null && reservePrice.compareTo(startingBid) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Reserve price is lower than starting bid");
        }

        this.startingBid = startingBid;
        this.reservePrice = reservePrice;
    }

    public Long getId() {
        return id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public BigDecimal getStartingBid() {
        return startingBid;
    }

    public BigDecimal getReservePrice() {
        return reservePrice;
    }

    public LotStatus getStatus() {
        return status;
    }

    public BigDecimal getCurrentBid() {
        return currentBid;
    }

    public Long getLeaderId() {
        return leaderId;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getPrice() {
        return currentBid != null ? currentBid : startingBid;
    }
}
