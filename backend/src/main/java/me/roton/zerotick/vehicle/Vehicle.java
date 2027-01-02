package me.roton.zerotick.vehicle;

import jakarta.persistence.*;
import me.roton.zerotick.yard.Yard;

import java.time.Instant;

@Entity
@Table(name = "vehicles")
public class Vehicle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long sellerId;
    private String vin;
    private String make;
    private String model;
    private Integer year;
    private String bodyType;
    private String engine;
    private String fuel;
    private String transmission;
    private String drive;
    private Integer odometerKm;

    @Enumerated(EnumType.STRING)
    private DamageType primaryDamage;

    @Enumerated(EnumType.STRING)
    private DamageType secondaryDamage;

    @Enumerated(EnumType.STRING)
    private TitleType titleType;

    private Boolean hasKeys;
    private Boolean runAndDrive;

    @ManyToOne(fetch = FetchType.LAZY)
    private Yard yard;

    private Long demoId;

    private Instant createdAt = Instant.now();

    protected Vehicle() {}

    public Vehicle(
        Long sellerId, String vin, String make, String model, Integer year,
        String bodyType, String engine, String fuel, String transmission, String drive,
        Integer odometerKm, DamageType primaryDamage, DamageType secondaryDamage, TitleType titleType,
        Boolean hasKeys, Boolean runAndDrive, Yard yard
    ) {
        this.sellerId = sellerId;
        this.vin = vin;
        this.make = make;
        this.model = model;
        this.year = year;
        this.bodyType = bodyType;
        this.engine = engine;
        this.fuel = fuel;
        this.transmission = transmission;
        this.drive = drive;
        this.odometerKm = odometerKm;
        this.primaryDamage = primaryDamage;
        this.secondaryDamage = secondaryDamage;
        this.titleType = titleType;
        this.hasKeys = hasKeys;
        this.runAndDrive = runAndDrive;
        this.yard = yard;
    }

    public Vehicle copy(String newVin, Yard newYard, Long newDemoId) {
        Vehicle copy = new Vehicle(
            sellerId, newVin, make, model, year, bodyType, engine, fuel, transmission, drive,
            odometerKm, primaryDamage, secondaryDamage, titleType, hasKeys, runAndDrive, newYard
        );
        copy.demoId = newDemoId;

        return copy;
    }

    public Long getId() {
        return id;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public String getVin() {
        return vin;
    }

    public String getMake() {
        return make;
    }

    public String getModel() {
        return model;
    }

    public Integer getYear() {
        return year;
    }

    public String getBodyType() {
        return bodyType;
    }

    public String getEngine() {
        return engine;
    }

    public String getFuel() {
        return fuel;
    }

    public String getTransmission() {
        return transmission;
    }

    public String getDrive() {
        return drive;
    }

    public Integer getOdometerKm() {
        return odometerKm;
    }

    public DamageType getPrimaryDamage() {
        return primaryDamage;
    }

    public DamageType getSecondaryDamage() {
        return secondaryDamage;
    }

    public TitleType getTitleType() {
        return titleType;
    }

    public Boolean getHasKeys() {
        return hasKeys;
    }

    public Boolean getRunAndDrive() {
        return runAndDrive;
    }

    public Yard getYard() {
        return yard;
    }

    public Long getDemoId() {
        return demoId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
