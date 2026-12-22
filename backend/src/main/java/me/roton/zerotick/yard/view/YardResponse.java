package me.roton.zerotick.yard.view;

import me.roton.zerotick.yard.Yard;

public record YardResponse(Long id, String name, String city, String country) {
    public static YardResponse from(Yard yard) {
        return new YardResponse(yard.getId(), yard.getName(), yard.getCity(), yard.getCountry());
    }
}
