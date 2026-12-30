package me.roton.zerotick.lane.runtime;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.common.metrics.Measured;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.engine.BidResult;
import me.roton.zerotick.lane.engine.LaneCommand;
import me.roton.zerotick.lane.engine.LaneEngine;
import me.roton.zerotick.lane.engine.LaneProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class LaneGateway {
    private final LaneRegistry registry;
    private final LaneRepository lanes;
    private final LaneProperties props;

    public LaneGateway(LaneRegistry registry, LaneRepository lanes, LaneProperties props) {
        this.registry = registry;
        this.lanes = lanes;
        this.props = props;
    }

    @Measured("zerotick.bids")
    public BidResult placeBid(long laneId, long lotId, long bidderId, BigDecimal amount) {
        LaneEngine engine = live(laneId);

        CompletableFuture<BidResult> reply = new CompletableFuture<>();
        engine.submit(new LaneCommand.PlaceBid(lotId, bidderId, amount, reply));

        return await(reply);
    }

    private <T> T await(CompletableFuture<T> reply) {
        try {
            return reply.get(props.replyTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof ApiException api) {
                throw api;
            }
            throw unknown();
        } catch (TimeoutException e) {
            reply.cancel(false);
            throw unknown();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unknown();
        }
    }

    public void setMaxBid(long laneId, long lotId, long bidderId, BigDecimal maxAmount) {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        live(laneId).submit(new LaneCommand.SetMaxBid(lotId, bidderId, maxAmount, reply));

        await(reply);
    }

    public void cancelMaxBid(long laneId, long lotId, long bidderId) {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        live(laneId).submit(new LaneCommand.CancelMaxBid(lotId, bidderId, reply));

        await(reply);
    }

    public void pause(long laneId) {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        running(laneId).submit(new LaneCommand.Pause(reply));

        await(reply);
    }

    public void resume(long laneId) {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        running(laneId).submit(new LaneCommand.Resume(reply));

        await(reply);
    }

    private LaneEngine running(long laneId) {
        if (!lanes.existsById(laneId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LANE_NOT_FOUND, "Lane not found");
        }

        Optional<LaneEngine> engine = registry.find(laneId);
        if (engine.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.INVALID_LANE_STATUS, "Invalid lane status");
        }

        return engine.get();
    }

    private LaneEngine live(long laneId) {
        return registry.find(laneId)
            .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, ErrorCode.LOT_NOT_LIVE, "Lot is not live"));
    }

    private static ApiException unknown() {
        return new ApiException(HttpStatus.GATEWAY_TIMEOUT, ErrorCode.RESULT_UNKNOWN, "Result is unknown, reload the lane");
    }
}
