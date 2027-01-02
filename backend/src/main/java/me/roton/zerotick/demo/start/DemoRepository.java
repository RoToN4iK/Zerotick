package me.roton.zerotick.demo.start;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface DemoRepository extends JpaRepository<Demo, Long> {
    @Query("""
        select d.id from Demo d
        where d.createdAt < :before
          and not exists (select l from Lane l where l.demoId = d.id and l.status <> FINISHED)
        """)
    List<Long> findFinished(Instant before);

    @Query("select count(distinct l.demoId) from Lane l where l.demoId is not null and l.status <> FINISHED")
    int countRunning();
}
