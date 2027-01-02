package me.roton.zerotick.demo.start;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "demos")
public class Demo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long guestId;
    private Instant createdAt = Instant.now();
    private Instant closedAt;

    @ElementCollection
    @CollectionTable(name = "demo_bots", joinColumns = @JoinColumn(name = "demo_id"))
    @Column(name = "user_id")
    private Set<Long> botIds = new HashSet<>();

    protected Demo() {
    }

    public Demo(Long guestId, Set<Long> botIds) {
        this.guestId = guestId;
        this.botIds.addAll(botIds);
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
