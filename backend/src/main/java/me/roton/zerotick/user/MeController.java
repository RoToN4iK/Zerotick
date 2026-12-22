package me.roton.zerotick.user;

import me.roton.zerotick.common.ApiException;
import me.roton.zerotick.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class MeController {
    private final UserRepository users;

    public MeController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/api/me")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return users.findById(Long.valueOf(Objects.requireNonNull(jwt.getSubject())))
            .map(UserResponse::from)
            .orElseThrow(() -> new ApiException(
                HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, "User no longer exists"
            ));
    }
}
