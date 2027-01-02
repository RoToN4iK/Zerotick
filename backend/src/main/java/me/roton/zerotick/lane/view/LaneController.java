package me.roton.zerotick.lane.view;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class LaneController {
    private final LaneViewService laneViewService;

    public LaneController(LaneViewService laneViewService) {
        this.laneViewService = laneViewService;
    }

    @GetMapping("/api/lanes")
    List<LaneSummary> list(@AuthenticationPrincipal Jwt jwt) {
        return laneViewService.list(viewerId(jwt));
    }

    @GetMapping("/api/lanes/{id}")
    LaneDetails get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return laneViewService.get(id, viewerId(jwt));
    }

    private static Long viewerId(Jwt jwt) {
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }
}
