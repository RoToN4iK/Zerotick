package me.roton.zerotick.lane.view;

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
    List<LaneSummary> list() {
        return laneViewService.list();
    }

    @GetMapping("/api/lanes/{id}")
    LaneDetails get(@PathVariable Long id) {
        return laneViewService.get(id);
    }
}
