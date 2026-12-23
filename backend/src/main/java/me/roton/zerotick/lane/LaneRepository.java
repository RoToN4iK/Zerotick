package me.roton.zerotick.lane;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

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
}
