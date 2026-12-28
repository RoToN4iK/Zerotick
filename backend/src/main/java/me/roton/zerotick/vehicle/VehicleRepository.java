package me.roton.zerotick.vehicle;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findForUpdate(Long id);
}
