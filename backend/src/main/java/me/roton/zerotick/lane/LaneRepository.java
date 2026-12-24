package me.roton.zerotick.lane;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface LaneRepository extends JpaRepository<Lane, Long> {
    @EntityGraph(attributePaths = "yard")
    List<Lane> findByStatusNotOrderByStartsAtAscIdAsc(LaneStatus status);

    @EntityGraph(attributePaths = "yard")
    Optional<Lane> findWithYardById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Lane l where l.id = :id")
    Optional<Lane> findForUpdate(Long id);

    boolean existsByYardId(Long yardId);

    List<Lane> findByStatusAndStartsAtLessThanEqual(LaneStatus status, Instant now);

    @Transactional
    @Modifying
    @Query("update Lane l set l.status = RUNNING where l.id = :id and l.status = SCHEDULED")
    int markRunning(Long id);

    List<Lane> findByStatus(LaneStatus status);
}
