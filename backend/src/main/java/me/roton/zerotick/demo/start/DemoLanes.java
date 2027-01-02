package me.roton.zerotick.demo.start;

import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.yard.Yard;
import me.roton.zerotick.yard.YardRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@Component
public class DemoLanes {
    private static final Duration TIME_TO_LOOK_AROUND = Duration.ofSeconds(10);

    private final DemoCars cars;
    private final LaneRepository lanes;
    private final YardRepository yards;
    private final Clock clock;

    public DemoLanes(DemoCars cars, LaneRepository lanes, YardRepository yards, Clock clock) {
        this.cars = cars;
        this.lanes = lanes;
        this.yards = yards;
        this.clock = clock;
    }

    @Transactional
    public List<Lane> open(Long demoId, int laneCount, int carsPerLane) {
        Yard yard = yards.findAllByOrderByName().getFirst();

        Iterator<Lot> deck = cars.take(demoId, yard, laneCount * carsPerLane).iterator();
        List<Lane> opened = new ArrayList<>();

        for (int i = 1; i <= laneCount; i++) {
            opened.add(openLane(demoId, yard, i));
        }

        for (int place = 1; place <= carsPerLane; place++) {
            for (Lane lane : opened) {
                if (!deck.hasNext()) {
                    return opened;
                }

                Lot lot = deck.next();
                lot.moveTo(LotStatus.LISTED);
                lot.putInLane(lane.getId(), place);
            }
        }

        return opened;
    }

    private Lane openLane(Long demoId, Yard yard, int number) {
        Instant startsAt = clock.instant().plus(TIME_TO_LOOK_AROUND);

        return lanes.save(new Lane(yard, "Demo lane " + number, startsAt, demoId));
    }
}
