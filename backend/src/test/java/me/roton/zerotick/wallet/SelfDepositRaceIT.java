package me.roton.zerotick.wallet;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.common.error.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class SelfDepositRaceIT extends ApiIT {
    @Autowired
    private WalletService walletService;

    @Test
    void parallelDepositsRespectLimit() throws Exception {
        String email = uniqueEmail();
        register(email);
        long userId = userId(email);

        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (int i = 0; i < 10; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        walletService.selfDeposit(userId, new BigDecimal("5000"));
                        succeeded.incrementAndGet();
                    } catch (ApiException e) {
                        rejected.incrementAndGet();
                    }
                    return null;
                }));
            }

            start.countDown();
            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        }

        BigDecimal selfDeposited = jdbc.queryForObject(
            "select self_deposited from wallets where user_id = ?", BigDecimal.class, userId);
        Integer entries = jdbc.queryForObject(
            "select count(*) from wallet_ledger where user_id = ? and deposit_source = 'SELF'", Integer.class, userId);

        assertThat(succeeded).hasValue(2);
        assertThat(rejected).hasValue(8);
        assertThat(selfDeposited).isEqualByComparingTo("10000");
        assertThat(entries).isEqualTo(2);
    }
}
