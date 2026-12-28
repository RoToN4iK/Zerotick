package me.roton.zerotick.vehicle.photo;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

@RestController
public class PhotoController {
    private final PhotoService service;

    public PhotoController(PhotoService service) {
        this.service = service;
    }

    @PostMapping("/api/seller/vehicles/{id}/photos/upload-url")
    @ResponseStatus(HttpStatus.OK)
    UploadLink uploadLink(@PathVariable Long id, @Valid @RequestBody UploadRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.uploadLink(sellerId(jwt), id, request);
    }

    @PostMapping("/api/seller/vehicles/{id}/photos")
    @ResponseStatus(HttpStatus.CREATED)
    PhotoResponse confirm(@PathVariable Long id, @Valid @RequestBody ConfirmRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.confirm(sellerId(jwt), id, request.key());
    }

    private static Long sellerId(Jwt jwt) {
        return Long.valueOf(Objects.requireNonNull(jwt.getSubject()));
    }
}
