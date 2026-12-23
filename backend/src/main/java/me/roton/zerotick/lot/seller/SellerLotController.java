package me.roton.zerotick.lot.seller;

import jakarta.validation.Valid;
import me.roton.zerotick.lot.LotStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@RestController
public class SellerLotController {
    private final SellerLotService lotService;

    public SellerLotController(SellerLotService lotService) {
        this.lotService = lotService;
    }

    @GetMapping("/api/seller/lots")
    List<SellerLotResponse> list(@AuthenticationPrincipal Jwt jwt) {

        return lotService.list(sellerId(jwt)).stream().map(SellerLotResponse::from).toList();
    }

    @PostMapping("/api/seller/lots")
    @ResponseStatus(HttpStatus.CREATED)
    SellerLotResponse create(@Valid @RequestBody CreateLotRequest request, @AuthenticationPrincipal Jwt jwt) {
        return SellerLotResponse.from(lotService.create(sellerId(jwt), request));
    }

    @PutMapping("/api/seller/lots/{id}")
    SellerLotResponse update(
        @PathVariable Long id,
        @Valid @RequestBody UpdateLotRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        return SellerLotResponse.from(lotService.update(sellerId(jwt), id, request));
    }

    @PostMapping("/api/seller/lots/{id}/publish")
    SellerLotResponse publish(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return SellerLotResponse.from(lotService.moveTo(sellerId(jwt), id, LotStatus.LISTED));
    }

    @PostMapping("/api/seller/lots/{id}/cancel")
    SellerLotResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return SellerLotResponse.from(lotService.moveTo(sellerId(jwt), id, LotStatus.CANCELED));
    }

    private static Long sellerId(Jwt jwt) {
        return Long.valueOf(Objects.requireNonNull(jwt.getSubject()));
    }
}
