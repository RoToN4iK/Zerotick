package me.roton.zerotick.lane.bid;

import jakarta.validation.Valid;
import me.roton.zerotick.lane.engine.BidResult;
import me.roton.zerotick.lane.runtime.LaneGateway;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class BidController {
    private final LaneGateway laneGateway;

    public BidController(LaneGateway laneGateway) {
        this.laneGateway = laneGateway;
    }

    @PostMapping("/api/lanes/{laneId}/lots/{lotId}/bids")
    BidResult placeBid(
        @PathVariable Long laneId,
        @PathVariable Long lotId,
        @Valid @RequestBody BidRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        return laneGateway.placeBid(laneId, lotId, bidderId(jwt), request.amount());
    }

    private static Long bidderId(Jwt jwt) {
        return Long.valueOf(Objects.requireNonNull(jwt.getSubject()));
    }
}
