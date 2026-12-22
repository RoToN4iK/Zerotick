package me.roton.zerotick.yard.admin;

import jakarta.validation.Valid;
import me.roton.zerotick.yard.Yard;
import me.roton.zerotick.yard.YardService;
import me.roton.zerotick.yard.view.YardResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdminYardController {
    private final YardService yardService;

    public AdminYardController(YardService yardService) {
        this.yardService = yardService;
    }

    @PostMapping("/api/admin/yards")
    @ResponseStatus(HttpStatus.CREATED)
    YardResponse create(@Valid @RequestBody YardRequest request) {
        Yard yard = yardService.create(request.name(), request.city(), request.country());

        return YardResponse.from(yard);
    }

    @PutMapping("/api/admin/yards/{id}")
    YardResponse update(@PathVariable Long id, @Valid @RequestBody YardRequest request) {
        Yard yard = yardService.update(id, request.name(), request.city(), request.country());

        return YardResponse.from(yard);
    }

    @DeleteMapping("/api/admin/yards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id) {
        yardService.delete(id);
    }
}
