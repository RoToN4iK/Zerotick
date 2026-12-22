package me.roton.zerotick.auth.session;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import me.roton.zerotick.auth.token.TokenResponse;
import me.roton.zerotick.auth.token.TokenService;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.user.User;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirements
@RestController
public class SessionController {
    private final SessionService sessionService;
    private final TokenService tokenService;
    private final RefreshCookie refreshCookie;

    public SessionController(SessionService sessionService, TokenService tokenService, RefreshCookie refreshCookie) {
        this.sessionService = sessionService;
        this.tokenService = tokenService;
        this.refreshCookie = refreshCookie;
    }

    @PostMapping("/api/auth/refresh")
    TokenResponse refresh(@CookieValue(name = RefreshCookie.NAME, required = false) String token) {
        if (token == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_REFRESH_TOKEN, "Invalid refresh token");
        }

        User user = sessionService.resume(token);
        return tokenService.issueAccess(user);
    }

    @PostMapping("/api/auth/logout")
    ResponseEntity<Void> logout(@CookieValue(name = RefreshCookie.NAME, required = false) String token) {
        if (token != null) {
            sessionService.close(token);
        }

        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshCookie.clear())
            .build();
    }
}
