package me.roton.zerotick.vehicle.photo;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.storage.PhotoStorage;
import me.roton.zerotick.vehicle.VehicleRepository;
import me.roton.zerotick.vehicle.photo.small.SmallPhotos;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PhotoService {
    private static final int MAX_PHOTOS = 15;

    private final VehicleRepository vehicles;
    private final PhotoStorage storage;
    private final VehiclePhotoRepository photos;
    private final SmallPhotos smallPhotos;
    private final TransactionTemplate transaction;

    public PhotoService(
        VehicleRepository vehicles, PhotoStorage storage,
        VehiclePhotoRepository photos, SmallPhotos smallPhotos, TransactionTemplate transaction
    ) {
        this.vehicles = vehicles;
        this.storage = storage;
        this.photos = photos;
        this.smallPhotos = smallPhotos;
        this.transaction = transaction;
    }

    UploadLink uploadLink(Long sellerId, Long vehicleId, UploadRequest request) {
        if (!vehicles.existsByIdAndSellerId(vehicleId, sellerId)) {
            throw notFound(ErrorCode.VEHICLE_NOT_FOUND, "Vehicle not found");
        }

        String key = String.format("vehicles/%s/%s.%s", vehicleId, UUID.randomUUID(), request.contentType().substring(6));
        URI uri = storage.uploadUrl(key, request.contentType(), request.size());

        return new UploadLink(key, uri);
    }

    PhotoResponse confirm(Long sellerId, Long vehicleId, String key) {
        if (!vehicles.existsByIdAndSellerId(vehicleId, sellerId)) {
            throw notFound(ErrorCode.VEHICLE_NOT_FOUND, "Vehicle not found");
        }

        if (!key.startsWith("vehicles/" + vehicleId + "/") || !storage.exists(key)) {
            throw notFound(ErrorCode.PHOTO_NOT_FOUND, "Photo not found");
        }

        Optional<VehiclePhoto> known = photos.findByVehicleIdAndObjectKey(vehicleId, key);
        if (known.isPresent() && known.get().getSmallKey() != null) {
            return PhotoResponse.from(known.get());
        }

        if (known.isEmpty() && photos.countByVehicleId(vehicleId) >= MAX_PHOTOS) {
            throw tooManyPhotos();
        }

        // Talks to the storage for seconds, so it must not hold a database connection or the lock below
        String smallKey = smallPhotos.create(key).orElse(null);

        return PhotoResponse.from(transaction.execute(status -> save(vehicleId, key, smallKey)));
    }

    private VehiclePhoto save(Long vehicleId, String key, String smallKey) {
        vehicles.findForUpdate(vehicleId);

        Optional<VehiclePhoto> photo = photos.findByVehicleIdAndObjectKey(vehicleId, key);
        if (photo.isPresent()) {
            if (smallKey != null) {
                photo.get().setSmallKey(smallKey);
            }

            return photo.get();
        }

        int count = photos.countByVehicleId(vehicleId);

        if (count >= MAX_PHOTOS) {
            throw tooManyPhotos();
        }

        return photos.save(new VehiclePhoto(vehicleId, key, smallKey, count));
    }

    public List<URI> urls(Long vehicleId) {
        return photos.findByVehicleIdOrderByPosition(vehicleId).stream()
            .map(photo -> storage.publicUrl(photo.getObjectKey()))
            .toList();
    }

    public Map<Long, URI> covers(List<Long> vehicleIds) {
        return photos.findByVehicleIdInAndPosition(vehicleIds, 0).stream()
            .collect(Collectors.toMap(
                VehiclePhoto::getVehicleId,
                photo -> storage.publicUrl(photo.getSmallKey() == null ? photo.getObjectKey() : photo.getSmallKey())
            ));
    }

    private static ApiException tooManyPhotos() {
        return new ApiException(HttpStatus.CONFLICT, ErrorCode.TOO_MANY_PHOTOS, "Too many photos");
    }

    private static ApiException notFound(ErrorCode errorCode, String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, errorCode, detail);
    }
}
