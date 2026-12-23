package me.roton.zerotick.lot;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LotRepository extends JpaRepository<Lot, Long> {
    boolean existsByVehicleIdAndStatusNot(Long vehicleId, LotStatus status);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    List<Lot> findByVehicleSellerIdOrderByIdDesc(Long sellerId);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    Optional<Lot> findByIdAndVehicleSellerId(Long id, Long sellerId);
}
