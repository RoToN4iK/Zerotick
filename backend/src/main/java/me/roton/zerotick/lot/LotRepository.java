package me.roton.zerotick.lot;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LotRepository extends JpaRepository<Lot, Long>, JpaSpecificationExecutor<Lot> {
    boolean existsByVehicleIdAndStatusNot(Long vehicleId, LotStatus status);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    List<Lot> findByVehicleSellerIdOrderByIdDesc(Long sellerId);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    Optional<Lot> findByIdAndVehicleSellerId(Long id, Long sellerId);

    @Override
    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    Page<Lot> findAll(Specification<Lot> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    Optional<Lot> findByIdAndStatusNotIn(Long id, Collection<LotStatus> statuses);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    List<Lot> findByLaneIdOrderBySequence(Long laneId);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.yard"})
    List<Lot> findByIdIn(Collection<Long> ids);

    @EntityGraph(attributePaths = "vehicle")
    Optional<Lot> findFirstByLaneIdAndStatusOrderBySequence(Long laneId, LotStatus status);

    @Query("select l.id from Lot l where l.status = LotStatus.ON_APPROVAL and l.approvalDeadline <= :now")
    List<Long> findOverdueApprovals(Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Lot l where l.id = :id")
    Optional<Lot> findForUpdate(Long id);

    @Query("""
        select l from Lot l join fetch l.vehicle v
        where v.demoId is null
          and l.id = (select max(last.id) from Lot last where last.vehicle = v)
          and exists (select p from VehiclePhoto p where p.vehicleId = v.id)
        """)
    List<Lot> findDemoOriginals();

    @Query("select l.vehicle.make from Lot l where l.id = :id")
    Optional<String> findMake(Long id);

    @Query("select distinct l.vehicle.make from Lot l where l.status in :statuses and l.vehicle.demoId is null order by l.vehicle.make")
    List<String> findMakes(Collection<LotStatus> statuses);
}
