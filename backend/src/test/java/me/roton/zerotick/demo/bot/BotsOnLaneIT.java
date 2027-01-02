package me.roton.zerotick.demo.bot;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.demo.start.Demo;
import me.roton.zerotick.demo.start.DemoRepository;
import me.roton.zerotick.lane.runtime.LaneGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@TestPropertySource(properties = {
    "zerotick.demo.enabled=true",
    "zerotick.demo.seller.answers=100ms",
    "zerotick.demo.bots[0].name=Ann",
    "zerotick.demo.bots[0].pays=0.9",
    "zerotick.demo.bots[0].loves=VOLKSWAGEN",
    "zerotick.demo.bots[0].pays-for-loved=1.1",
    "zerotick.demo.bots[0].thinks=40ms",
    "zerotick.demo.bots[1].name=Bob",
    "zerotick.demo.bots[1].pays=0.5",
    "zerotick.demo.bots[1].loves=VOLKSWAGEN",
    "zerotick.demo.bots[1].pays-for-loved=1.2",
    "zerotick.demo.bots[1].thinks=40ms"
})
class BotsOnLaneIT extends ApiIT {
    @Autowired
    BotAccounts accounts;

    @Autowired
    LaneGateway gateway;

    @Autowired
    DemoRepository demos;

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @Test
    void botsFightAndWinnerPays() throws Exception {
        long lot = listLot(sellerToken(uniqueEmail()), "500", "1000");
        startNow(scheduleLane(lot));

        waitForLot(lot, "PAID");

        assertThat(price(lot)).isBetween(new BigDecimal("1100"), new BigDecimal("1200"));
        assertThat(accounts.all().get(leader(lot)).name()).isEqualTo("Bob");
    }

    @Test
    void sellerAcceptsPriceCloseToReserve() throws Exception {
        long buyer = quickBuyer(1000);
        long lot = listLot(sellerToken(uniqueEmail()), "500", "1000");
        nobodyLoves(lot);
        long lane = scheduleLane(lot);
        startNow(lane);
        waitForLot(lot, "LIVE");

        gateway.placeBid(lane, lot, buyer, new BigDecimal("850"));
        waitForLot(lot, "PAID");

        assertThat(price(lot)).isEqualByComparingTo("875");
        assertThat(accounts.all().get(leader(lot)).name()).isEqualTo("Ann");
    }

    @Test
    void sellerRejectsLowPrice() throws Exception {
        long lot = listLot(sellerToken(uniqueEmail()), "500", "1000");
        nobodyLoves(lot);
        startNow(scheduleLane(lot));

        waitForLot(lot, "NOT_SOLD");
    }

    @Test
    void onlyInvitedBotComesToDemo() throws Exception {
        long ann = accounts.all().entrySet().stream().filter(bot -> bot.getValue().name().equals("Ann")).findFirst().orElseThrow().getKey();
        long demo = demos.save(new Demo(quickBuyer(1000), Set.of(ann))).getId();
        long lot = listLot(sellerToken(uniqueEmail()), "500", "1000");
        long lane = scheduleLane(lot);
        jdbc.update("update lanes set demo_id = ? where id = ?", demo, lane);
        startNow(lane);

        waitForLot(lot, "NOT_SOLD");
        assertThat(jdbc.queryForList("select bidder_id from bids where lot_id = ?", Long.class, lot)).containsExactly(ann);
    }

    @Test
    void personWinsAboveTheirLimits() throws Exception {
        long buyer = quickBuyer(1000);
        long lot = listLot(sellerToken(uniqueEmail()), "500", "1000");
        long lane = scheduleLane(lot);
        startNow(lane);
        waitForLot(lot, "LIVE");

        gateway.placeBid(lane, lot, buyer, new BigDecimal("5000"));
        waitForLot(lot, "SOLD");

        assertThat(leader(lot)).isEqualTo(buyer);
        assertThat(price(lot)).isEqualByComparingTo("5000");
    }

    @Test
    void botsHaveMoneyForAnyDemoCar() {
        assertThat(accounts.all()).hasSize(2).allSatisfy((id, bot) -> assertThat(
            jdbc.queryForObject("select deposit from wallets where user_id = ?", BigDecimal.class, id)
        ).isEqualByComparingTo("52000"));
    }

    private void nobodyLoves(long lot) {
        jdbc.update("update vehicles set make = 'SKODA' where id = (select vehicle_id from lots where id = ?)", lot);
    }

    private void startNow(long lane) {
        jdbc.update("update lanes set starts_at = now() where id = ?", lane);
    }

    private void waitForLot(long lot, String status) {
        await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofMillis(50))
            .until(() -> status.equals(jdbc.queryForObject("select status from lots where id = ?", String.class, lot)));
    }

    private BigDecimal price(long lot) {
        return jdbc.queryForObject("select current_bid from lots where id = ?", BigDecimal.class, lot);
    }

    private long leader(long lot) {
        return jdbc.queryForObject("select leader_id from lots where id = ?", Long.class, lot);
    }
}
