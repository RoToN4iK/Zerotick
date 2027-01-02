package me.roton.zerotick.lane;

import jakarta.persistence.*;
import me.roton.zerotick.yard.Yard;

import java.time.Instant;

@Entity
@Table(name = "lanes")
public class Lane {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Yard yard;

    private String name;

    private Instant startsAt;

    @Enumerated(EnumType.STRING)
    private LaneStatus status = LaneStatus.SCHEDULED;

    private Long currentLotId;

    private Long demoId;

    private Instant createdAt = Instant.now();

    protected Lane() {}

    public Lane(Yard yard, String name, Instant startsAt) {
        this.yard = yard;
        this.name = name;
        this.startsAt = startsAt;
    }

    public Lane(Yard yard, String name, Instant startsAt, Long demoId) {
        this(yard, name, startsAt);
        this.demoId = demoId;
    }

    public void update(String name, Instant startsAt) {
        this.name = name;
        this.startsAt = startsAt;
    }

    public void showLot(Long lotId) {
        currentLotId = lotId;
    }

    public void finish() {
        status = LaneStatus.FINISHED;
        currentLotId = null;
    }

    public void pause() {
        status = LaneStatus.PAUSED;
    }

    public void resume() {
        status = LaneStatus.RUNNING;
    }

    public Long getDemoId() {
        return demoId;
    }

    public Long getId() {
        return id;
    }

    public Yard getYard() {
        return yard;
    }

    public String getName() {
        return name;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public LaneStatus getStatus() {
        return status;
    }

    public Long getCurrentLotId() {
        return currentLotId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
