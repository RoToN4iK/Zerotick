package me.roton.zerotick.bidding;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BidRepository extends JpaRepository<Bid, Long> {
    List<Bid> findTop50ByLotIdOrderByIdDesc(Long lotId);

    List<Bid> findTop3ByLotIdOrderByIdDesc(Long lotId);
}
