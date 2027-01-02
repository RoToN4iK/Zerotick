package me.roton.zerotick.lane;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface LaneRepository extends JpaRepository<Lane, Long> {
    @EntityGraph(attributePaths = "yard")
    @Query("""
        select l from Lane l
        where l.status <> FINISHED
          and (l.demoId is null or l.demoId in (select d.id from Demo d where d.guestId = :viewerId))
        order by l.startsAt, l.id
        """)
    List<Lane> findVisible(Long viewerId);

    @Query("""
        select count(l) > 0 from Lane l
        where l.id = :laneId
          and (l.demoId is null or exists (select d from Demo d where d.id = l.demoId and :botId member of d.botIds))
        """)
    boolean isBotWelcome(Long laneId, Long botId);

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
