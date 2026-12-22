package me.roton.zerotick.yard.view;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import me.roton.zerotick.yard.YardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@SecurityRequirements
public class YardController {
    private final YardService yardService;

    public YardController(YardService yardService) {
        this.yardService = yardService;
    }

    @GetMapping("/api/yards")
    public List<YardResponse> yards() {
        return yardService.list().stream().map(YardResponse::from).toList();
    }
}
