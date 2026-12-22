package me.roton.zerotick.wallet.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {
    List<LedgerEntry> findTop20ByUserIdOrderByIdDesc(Long userId);
}
