package me.roton.zerotick.lane.admin;

import me.roton.zerotick.lane.runtime.LaneGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LaneControlController {
    private final LaneGateway laneGateway;

    public LaneControlController(LaneGateway laneGateway) {
        this.laneGateway = laneGateway;
    }

    @PostMapping("/api/admin/lanes/{id}/pause")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pause(@PathVariable Long id) {
        laneGateway.pause(id);
    }

    @PostMapping("/api/admin/lanes/{id}/resume")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resume(@PathVariable Long id) {
        laneGateway.resume(id);
    }
}
