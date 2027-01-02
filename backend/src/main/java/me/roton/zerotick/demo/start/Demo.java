package me.roton.zerotick.demo.start;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "demos")
public class Demo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long guestId;
    private Instant createdAt = Instant.now();
    private Instant closedAt;

    protected Demo() {
    }

    public Demo(Long guestId) {
        this.guestId = guestId;
    }

    public Long getId() {
        return id;
    }

    public Long getGuestId() {
        return guestId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
