package me.roton.zerotick.auth.register;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import me.roton.zerotick.auth.session.RefreshCookie;
import me.roton.zerotick.auth.session.SessionService;
import me.roton.zerotick.auth.token.TokenResponse;
import me.roton.zerotick.auth.token.TokenService;
import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirements
@RestController
public class RegisterController {
    private final UserService userService;
    private final TokenService tokenService;
    private final SessionService sessionService;
    private final RefreshCookie refreshCookie;

    public RegisterController(UserService userService, TokenService tokenService, SessionService sessionService, RefreshCookie refreshCookie) {
        this.userService = userService;
        this.tokenService = tokenService;
        this.sessionService = sessionService;
        this.refreshCookie = refreshCookie;
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    TokenResponse register(@Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        User user = userService.create(request.email(), request.password(), request.displayName(), Role.BUYER);

        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.create(sessionService.open(user)));
        return tokenService.issueAccess(user);
    }
}
