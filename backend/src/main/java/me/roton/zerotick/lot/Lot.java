package me.roton.zerotick.lot;

import jakarta.persistence.*;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.vehicle.Vehicle;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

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

    private Long laneId;
    private Integer sequence;
    private Instant closesAt;
    private boolean lastChance;
    private Instant soldAt;
    private Instant approvalDeadline;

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

        if (next == LotStatus.LISTED || next == LotStatus.CANCELED) {
            leaveLane();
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

    public void putInLane(Long laneId, int sequence) {
        if (!Objects.equals(this.laneId, laneId) || this.laneId == null) {
            moveTo(LotStatus.PRE_BIDDING);
        }

        this.laneId = laneId;
        this.sequence = sequence;
    }

    private void leaveLane() {
        this.laneId = null;
        this.sequence = null;
        this.currentBid = null;
        this.leaderId = null;
        this.closesAt = null;
        this.lastChance = false;
        this.approvalDeadline = null;
    }

    public void open(Instant closesAt) {
        this.moveTo(LotStatus.LIVE);

        this.closesAt = closesAt;
    }

    public void acceptBid(Long bidderId, BigDecimal amount, Instant closesAt) {
        this.leaderId = bidderId;
        this.currentBid = amount;
        this.closesAt = closesAt;
    }

    public void close(Instant now, Instant approvalDeadline) {
        this.lastChance = false;

        if (leaderId == null) {
            this.moveTo(LotStatus.NOT_SOLD);
            return;
        }

        if (reservePrice == null || currentBid.compareTo(reservePrice) >= 0) {
            this.moveTo(LotStatus.SOLD);
            this.soldAt = now;

            return;
        }

        this.moveTo(LotStatus.ON_APPROVAL);
        this.approvalDeadline = approvalDeadline;
    }

    public void extend(Instant closesAt) {
        this.closesAt = closesAt;
        this.lastChance = false;
    }

    public void startLastChance(Instant closesAt) {
        this.closesAt = closesAt;
        this.lastChance = true;
    }

    public void approve(Instant now) {
        checkOnApproval();

        moveTo(LotStatus.SOLD);
        this.soldAt = now;
        this.approvalDeadline = null;
    }

    public void reject() {
        checkOnApproval();

        moveTo(LotStatus.NOT_SOLD);
        this.approvalDeadline = null;
    }

    private void checkOnApproval() {
        if (this.status != LotStatus.ON_APPROVAL) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.INVALID_LOT_STATUS, "Lot is not on approval");
        }
    }

    public Long getLaneId() {
        return laneId;
    }

    public Integer getSequence() {
        return sequence;
    }

    public Instant getClosesAt() {
        return closesAt;
    }

    public boolean isLastChance() {
        return lastChance;
    }

    public Instant getApprovalDeadline() {
        return approvalDeadline;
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
