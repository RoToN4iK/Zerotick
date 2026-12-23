package me.roton.zerotick.lot;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static me.roton.zerotick.lot.LotStatus.CANCELED;
import static me.roton.zerotick.lot.LotStatus.DRAFT;
import static me.roton.zerotick.lot.LotStatus.LISTED;
import static me.roton.zerotick.lot.LotStatus.LIVE;
import static me.roton.zerotick.lot.LotStatus.NOT_SOLD;
import static me.roton.zerotick.lot.LotStatus.ON_APPROVAL;
import static me.roton.zerotick.lot.LotStatus.PAID;
import static me.roton.zerotick.lot.LotStatus.PRE_BIDDING;
import static me.roton.zerotick.lot.LotStatus.SOLD;
import static org.assertj.core.api.Assertions.assertThat;

class LotStatusTest {
    private static final Map<LotStatus, Set<LotStatus>> ALLOWED = Map.of(
        DRAFT, Set.of(LISTED),
        LISTED, Set.of(PRE_BIDDING, CANCELED),
        PRE_BIDDING, Set.of(LIVE, LISTED, CANCELED),
        LIVE, Set.of(SOLD, ON_APPROVAL, NOT_SOLD),
        ON_APPROVAL, Set.of(SOLD, NOT_SOLD),
        SOLD, Set.of(PAID),
        NOT_SOLD, Set.of(LISTED),
        PAID, Set.of(),
        CANCELED, Set.of()
    );

    @Test
    void onlyListedTransitionsAreAllowed() {
        for (LotStatus from : LotStatus.values()) {
            for (LotStatus to : LotStatus.values()) {
                assertThat(from.canMoveTo(to)).as(from + " -> " + to).isEqualTo(ALLOWED.get(from).contains(to));
            }
        }
    }
}
