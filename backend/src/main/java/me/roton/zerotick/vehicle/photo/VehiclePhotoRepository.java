package me.roton.zerotick.vehicle.photo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VehiclePhotoRepository extends JpaRepository<VehiclePhoto, Long> {
    Optional<VehiclePhoto> findByVehicleIdAndObjectKey(Long vehicleId, String objectKey);

    int countByVehicleId(Long vehicleId);

    List<VehiclePhoto> findByVehicleIdOrderByPosition(Long vehicleId);

    List<VehiclePhoto> findByVehicleIdInAndPosition(Collection<Long> vehicleIds, Integer position);
}
