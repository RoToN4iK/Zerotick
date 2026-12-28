package me.roton.zerotick.vehicle.photo;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "vehicle_photos")
public class VehiclePhoto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long vehicleId;
    private String objectKey;
    private Integer position;
    private Instant uploadedAt = Instant.now();

    protected VehiclePhoto() {
    }

    public VehiclePhoto(Long vehicleId, String objectKey, Integer position) {
        this.vehicleId = vehicleId;
        this.objectKey = objectKey;
        this.position = position;
    }

    public Long getId() {
        return id;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public Integer getPosition() {
        return position;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
