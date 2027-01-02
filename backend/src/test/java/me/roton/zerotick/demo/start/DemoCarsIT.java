package me.roton.zerotick.demo.start;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.yard.Yard;
import me.roton.zerotick.yard.YardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class DemoCarsIT extends ApiIT {
    @Autowired
    DemoCars cars;

    @Autowired
    DemoRepository demos;

    @Autowired
    YardRepository yards;

    private final List<Long> originals = new ArrayList<>();
    private Long demo;
    private Yard yard;

    @BeforeEach
    void threeCarsWithPhotos() throws Exception {
        String seller = sellerToken(uniqueEmail());
        for (int i = 0; i < 3; i++) {
            long lot = listLot(seller, "2000", "null");
            addPhoto(lot, 0);
            addPhoto(lot, 1);
            originals.add(lot);
        }

        demo = demos.save(new Demo(quickBuyer(1000), Set.of())).getId();
        yard = yards.findAllByOrderByName().getFirst();
    }

    @Test
    void takesAsManyCarsAsAsked() {
        List<Lot> taken = cars.take(demo, yard, 2);

        assertThat(taken).hasSize(2);
        assertThat(demoVehicles()).isEqualTo(2);
    }

    @Test
    void copiesAreNewCarsInTheRightYard() {
        List<Lot> taken = cars.take(demo, yard, 3);

        assertThat(taken).allSatisfy(lot -> {
            assertThat(lot.getVehicle().getDemoId()).isEqualTo(demo);
            assertThat(lot.getVehicle().getYard().getId()).isEqualTo(yard.getId());
            assertThat(lot.getVehicle().getVin()).hasSize(17).contains("DEM");
            assertThat(originals).doesNotContain(lot.getId());
        });
    }

    @Test
    void reserveIsHalfAboveStartingBid() {
        assertThat(cars.take(demo, yard, 3)).allSatisfy(lot ->
            assertThat(lot.getReservePrice()).isEqualByComparingTo(lot.getStartingBid().multiply(new BigDecimal("1.5")))
        );
    }

    @Test
    void photosComeAlongInTheSameOrder() {
        Set<List<String>> known = new HashSet<>();
        for (Long id : jdbc.queryForList("select id from vehicles where demo_id is null", Long.class)) {
            known.add(keys(id));
        }

        assertThat(cars.take(demo, yard, 3)).allSatisfy(lot ->
            assertThat(keys(lot.getVehicle().getId())).isNotEmpty().isIn(known)
        );
    }

    @Test
    void oneDemoNeverGetsTheSameCarTwice() {
        int all = originalsInDatabase();

        List<Lot> taken = cars.take(demo, yard, all + 10);

        assertThat(taken).hasSize(all);
        assertThat(taken.stream().map(lot -> keys(lot.getVehicle().getId()))).doesNotHaveDuplicates();
    }

    @Test
    void copiesAreNotCopiedAgain() {
        int before = originalsInDatabase();

        cars.take(demo, yard, 3);

        assertThat(cars.take(demo, yard, before + 10)).hasSize(before);
    }

    @Test
    void originalsStayAsTheyWere() {
        List<Map<String, Object>> before = originalLots();

        cars.take(demo, yard, 3);

        assertThat(originalLots()).isEqualTo(before);
    }

    private List<Map<String, Object>> originalLots() {
        return jdbc.queryForList("""
            select l.id, l.status, l.starting_bid, l.reserve_price, l.lane_id, v.vin, v.yard_id
            from lots l join vehicles v on v.id = l.vehicle_id where v.demo_id is null order by l.id
            """);
    }

    private int originalsInDatabase() {
        return jdbc.queryForObject("""
            select count(distinct v.id) from vehicles v join lots l on l.vehicle_id = v.id
            join vehicle_photos p on p.vehicle_id = v.id where v.demo_id is null
            """, Integer.class);
    }

    private int demoVehicles() {
        return jdbc.queryForObject("select count(*) from vehicles where demo_id = ?", Integer.class, demo);
    }

    private List<String> keys(Long vehicleId) {
        return jdbc.queryForList("select object_key from vehicle_photos where vehicle_id = ? order by position", String.class, vehicleId);
    }
}
