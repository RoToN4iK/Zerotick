package me.roton.zerotick.vehicle.photo;

public record PhotoResponse(Long id, String key, Integer position) {
    public static PhotoResponse from(VehiclePhoto photo) {
        return new PhotoResponse(photo.getId(), photo.getObjectKey(), photo.getPosition());
    }
}
