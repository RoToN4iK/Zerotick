package me.roton.zerotick.vehicle.seller;

import jakarta.validation.Valid;
import me.roton.zerotick.vehicle.Vehicle;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@RestController
public class SellerVehicleController {
    private final VehicleService vehicleService;

    public SellerVehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping("/api/seller/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    VehicleResponse create(@Valid @RequestBody VehicleRequest request, @AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(Objects.requireNonNull(jwt.getSubject()));

        Vehicle vehicle = vehicleService.create(userId, request);
        return VehicleResponse.from(vehicle);
    }

    @GetMapping("/api/seller/vehicles")
    List<VehicleResponse> vehicles(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(Objects.requireNonNull(jwt.getSubject()));

        return vehicleService.list(userId).stream().map(VehicleResponse::from).toList();
    }
}
