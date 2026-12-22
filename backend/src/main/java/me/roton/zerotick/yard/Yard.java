package me.roton.zerotick.yard;

import jakarta.persistence.*;

@Entity
@Table(name = "yards")
public class Yard {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private String city;

    private String country;

    public Yard(String name, String city, String country) {
        this.name = name;
        this.city = city;
        this.country = country;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCity() {
        return city;
    }

    public String getCountry() {
        return country;
    }
    protected Yard() {}

    public void update(String name, String city, String country) {
        this.name = name;
        this.city = city;
        this.country = country;
    }
}
