package me.roton.zerotick.vehicle;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    boolean existsByVin(String value);

    boolean existsByYardId(Long yardId);

    @EntityGraph(attributePaths = "yard")
    List<Vehicle> findBySellerIdOrderByIdDesc(Long sellerId);

    @EntityGraph(attributePaths = "yard")
    Optional<Vehicle> findByIdAndSellerId(Long id, Long sellerId);

    boolean existsByIdAndSellerId(Long id, Long sellerId);
}
