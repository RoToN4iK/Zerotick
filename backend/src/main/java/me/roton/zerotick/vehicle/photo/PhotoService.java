package me.roton.zerotick.vehicle.photo;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.storage.PhotoStorage;
import me.roton.zerotick.vehicle.VehicleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.UUID;

@Service
public class PhotoService {
    private final VehicleRepository vehicles;
    private final PhotoStorage storage;

    public PhotoService(VehicleRepository vehicles, PhotoStorage storage) {
        this.vehicles = vehicles;
        this.storage = storage;
    }

    UploadLink uploadLink(Long sellerId, Long vehicleId, UploadRequest request) {
        if (!vehicles.existsByIdAndSellerId(vehicleId, sellerId)) {
            throw notFound("Vehicle not found");
        }

        String key = String.format("vehicles/%s/%s.%s", vehicleId, UUID.randomUUID(), request.contentType().substring(6));
        URI uri = storage.uploadUrl(key, request.contentType(), request.size());

        return new UploadLink(key, uri);
    }

    private static ApiException notFound(String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.VEHICLE_NOT_FOUND, detail);
    }
}
