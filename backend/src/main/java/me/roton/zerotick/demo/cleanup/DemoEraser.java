package me.roton.zerotick.demo.cleanup;

import me.roton.zerotick.wallet.WalletService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
public class DemoEraser {
    private static final String LOTS = "(select l.id from lots l join lanes n on n.id = l.lane_id where n.demo_id = :demo)";
    private static final String CARS = "(select id from vehicles where demo_id = :demo)";
    private static final String BUSY_ELSEWHERE = """
        exists (select 1 from bids where bidder_id = :guest)
        or exists (select 1 from max_bids where bidder_id = :guest)
        or exists (select 1 from lots where leader_id = :guest)
        """;

    private final JdbcClient jdbc;
    private final WalletService walletService;

    public DemoEraser(JdbcClient jdbc, WalletService walletService) {
        this.jdbc = jdbc;
        this.walletService = walletService;
    }

    @Transactional
    public void erase(long demoId) {
        long guestId = jdbc.sql("select guest_id from demos where id = :demo").param("demo", demoId).query(Long.class).single();

        returnMoney(demoId);

        // The order matters: first the rows that point at others, then the others
        delete(demoId, "delete from wallet_ledger where lot_id in " + LOTS);
        delete(demoId, "delete from max_bids where lot_id in " + LOTS);
        delete(demoId, "delete from bids where lot_id in " + LOTS);
        delete(demoId, "update lanes set current_lot_id = null where demo_id = :demo");
        delete(demoId, "delete from lots where vehicle_id in " + CARS);
        delete(demoId, "delete from vehicle_photos where vehicle_id in " + CARS);
        delete(demoId, "delete from vehicles where demo_id = :demo");
        delete(demoId, "delete from lanes where demo_id = :demo");
        delete(demoId, "delete from demo_bots where demo_id = :demo");
        delete(demoId, "delete from demos where id = :demo");

        eraseGuest(guestId);
    }

    private void returnMoney(long demoId) {
        jdbc.sql("""
                select l.id, l.leader_id, l.current_bid from lots l
                where l.leader_id is not null and l.status in ('PRE_BIDDING', 'LIVE', 'SOLD', 'ON_APPROVAL') and l.id in
                """ + LOTS)
            .param("demo", demoId)
            .query((row, i) -> new Held(row.getLong("id"), row.getLong("leader_id"), row.getBigDecimal("current_bid")))
            .list()
            .forEach(held -> walletService.release(held.leaderId(), held.lotId(), held.amount()));
    }

    // A guest may have bid on an ordinary auction too. Then the account stays, or that auction would lose its bidder
    private void eraseGuest(long guestId) {
        boolean busy = jdbc.sql("select " + BUSY_ELSEWHERE).param("guest", guestId).query(Boolean.class).single();
        if (busy) {
            return;
        }

        jdbc.sql("delete from wallet_ledger where user_id = :guest").param("guest", guestId).update();
        jdbc.sql("delete from wallets where user_id = :guest").param("guest", guestId).update();
        jdbc.sql("delete from users where id = :guest").param("guest", guestId).update();
    }

    private void delete(long demoId, String sql) {
        jdbc.sql(sql).param("demo", demoId).update();
    }

    private record Held(long lotId, long leaderId, BigDecimal amount) {
    }
}
