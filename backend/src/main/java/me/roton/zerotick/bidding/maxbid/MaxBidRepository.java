package me.roton.zerotick.bidding.maxbid;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MaxBidRepository extends JpaRepository<MaxBid, Long> {
    List<MaxBid> findByLotIdAndStatusOrderById(Long lotId, MaxBidStatus status);

    Optional<MaxBid> findFirstByLotIdAndBidderIdOrderByIdDesc(Long lotId, Long bidderId);
}
