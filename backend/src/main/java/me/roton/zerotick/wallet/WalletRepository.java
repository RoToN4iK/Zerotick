package me.roton.zerotick.wallet;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface WalletRepository extends JpaRepository<Wallet, Long> {
    @Modifying
    @Query("""
    update Wallet w
    set w.deposit = w.deposit + :amount, w.selfDeposited = w.selfDeposited + :amount, w.version = w.version + 1
    where w.userId = :userId and w.selfDeposited + :amount <= :limit
    """)
    int addSelfDeposit(Long userId, BigDecimal amount, BigDecimal limit);

    @Modifying
    @Query("""
    update Wallet w
    set w.deposit = w.deposit + :amount, w.version = w.version + 1
    where w.userId = :userId
    """)
    int addDeposit(Long userId, BigDecimal amount);

    @Modifying
    @Query("""
    update Wallet w
    set w.reserved = w.reserved + :amount, w.version = w.version + 1
    where w.userId = :userId and w.deposit * :multiplier - w.reserved >= :amount
    """)
    int reserve(Long userId, BigDecimal amount, BigDecimal multiplier);

    @Modifying
    @Query("""
    update Wallet w
    set w.reserved = w.reserved - :amount, w.version = w.version + 1
    where w.userId = :userId
    """)
    int release(Long userId, BigDecimal amount);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.userId in :userIds order by w.userId")
    List<Wallet> findForUpdate(Collection<Long> userIds);
}
