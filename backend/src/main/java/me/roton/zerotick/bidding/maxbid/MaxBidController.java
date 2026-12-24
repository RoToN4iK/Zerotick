package me.roton.zerotick.bidding.maxbid;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

@RestController
public class MaxBidController {
    private final MaxBidService maxBidService;

    public MaxBidController(MaxBidService maxBidService) {
        this.maxBidService = maxBidService;
    }

    @PostMapping("/api/lots/{id}/max-bids")
    MaxBidResponse set(
        @PathVariable Long id,
        @Valid @RequestBody MaxBidRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        return maxBidService.set(id, bidderId(jwt), request.maxAmount());
    }

    @GetMapping("/api/lots/{id}/max-bids/me")
    MaxBidResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return maxBidService.get(id, bidderId(jwt));
    }

    @DeleteMapping("/api/lots/{id}/max-bids/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        maxBidService.cancel(id, bidderId(jwt));
    }

    private static Long bidderId(Jwt jwt) {
        return Long.valueOf(Objects.requireNonNull(jwt.getSubject()));
    }
}
