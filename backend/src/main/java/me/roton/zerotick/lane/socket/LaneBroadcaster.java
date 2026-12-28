package me.roton.zerotick.lane.socket;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BidderAlias;
import me.roton.zerotick.lane.engine.LaneEvent;
import me.roton.zerotick.lane.engine.LaneProperties;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lot.LotStatus;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class LaneBroadcaster {
    private final SimpMessagingTemplate messaging;
    private final BidSteps steps;
    private final BidderAlias alias;
    private final LaneProperties props;

    public LaneBroadcaster(SimpMessagingTemplate messaging, BidSteps steps, BidderAlias alias, LaneProperties props) {
        this.messaging = messaging;
        this.steps = steps;
        this.alias = alias;
        this.props = props;
    }

    @EventListener
    void onLaneEvent(LaneEvent event) {
        LaneMessage message = switch (event) {
            case LaneEvent.LotOpened e -> live(LaneMessage.Type.LOT_OPENED, e, e.lot());
            case LaneEvent.BidPlaced e -> live(LaneMessage.Type.BID_PLACED, e, e.lot());
            case LaneEvent.LastChance e -> live(LaneMessage.Type.LAST_CHANCE, e, e.lot());
            case LaneEvent.LotResumed e -> live(LaneMessage.Type.LOT_RESUMED, e, e.lot());
            case LaneEvent.LotClosed e -> closed(e);
            case LaneEvent.LanePaused e -> plain(LaneMessage.Type.LANE_PAUSED, e);
            case LaneEvent.LaneFinished e -> plain(LaneMessage.Type.LANE_FINISHED, e);
        };

        messaging.convertAndSend("/topic/lanes/" + event.laneId(), message);
    }

    private LaneMessage live(LaneMessage.Type type, LaneEvent event, LiveLot lot) {
        return new LaneMessage(
            type,
            event.seq(),
            event.laneId(),
            event.serverTime(),
            lot.id(),
            lot.currentBid(),
            steps.minimumNext(lot.startingBid(), lot.currentBid()),
            leader(lot),
            lot.closesAt(),
            props.round(lot.leaderId() != null, lot.lastChance()).toSeconds(),
            LotStatus.LIVE
        );
    }

    private LaneMessage closed(LaneEvent.LotClosed event) {
        LiveLot lot = event.lot();

        return new LaneMessage(
            LaneMessage.Type.LOT_CLOSED, event.seq(), event.laneId(), event.serverTime(),
            lot.id(), lot.currentBid(), null, leader(lot), null, null, event.status()
        );
    }

    private LaneMessage plain(LaneMessage.Type type, LaneEvent event) {
        return new LaneMessage(
            type, event.seq(), event.laneId(), event.serverTime(),
            null, null, null, null, null, null, null
        );
    }

    private String leader(LiveLot lot) {
        return lot.leaderId() == null ? null : alias.of(lot.leaderId());
    }
}
