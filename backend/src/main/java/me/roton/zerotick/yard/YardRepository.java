package me.roton.zerotick.yard;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface YardRepository extends JpaRepository<Yard, Long> {
    List<Yard> findAllByOrderByName();
}
