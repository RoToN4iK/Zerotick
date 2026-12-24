package me.roton.zerotick.lane.admin;

import jakarta.validation.Valid;
import me.roton.zerotick.lane.view.LaneDetails;
import me.roton.zerotick.lane.view.LaneViewService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdminLaneController {
    private final AdminLaneService laneService;
    private final LaneViewService laneViewService;

    public AdminLaneController(AdminLaneService laneService, LaneViewService laneViewService) {
        this.laneService = laneService;
        this.laneViewService = laneViewService;
    }

    @PostMapping("/api/admin/lanes")
    @ResponseStatus(HttpStatus.CREATED)
    LaneDetails create(@Valid @RequestBody CreateLaneRequest request) {
        return laneViewService.get(laneService.create(request), null);
    }

    @PutMapping("/api/admin/lanes/{id}")
    LaneDetails update(@PathVariable Long id, @Valid @RequestBody UpdateLaneRequest request) {
        laneService.update(id, request);

        return laneViewService.get(id, null);
    }

    @PutMapping("/api/admin/lanes/{id}/lots")
    LaneDetails setLots(@PathVariable Long id, @Valid @RequestBody LaneLotsRequest request) {
        laneService.setLots(id, request.lotIds());

        return laneViewService.get(id, null);
    }

    @DeleteMapping("/api/admin/lanes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id) {
        laneService.delete(id);
    }
}
