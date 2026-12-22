package me.roton.zerotick.auth.login;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import me.roton.zerotick.auth.session.RefreshCookie;
import me.roton.zerotick.auth.session.SessionService;
import me.roton.zerotick.auth.token.TokenResponse;
import me.roton.zerotick.auth.token.TokenService;
import me.roton.zerotick.user.User;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirements
@RestController
public class LoginController {
    private final LoginService loginService;
    private final TokenService tokenService;
    private final SessionService sessionService;
    private final RefreshCookie refreshCookie;

    public LoginController(LoginService loginService, TokenService tokenService, SessionService sessionService, RefreshCookie refreshCookie) {
        this.loginService = loginService;
        this.tokenService = tokenService;
        this.sessionService = sessionService;
        this.refreshCookie = refreshCookie;
    }

    @PostMapping("/api/auth/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        User user = loginService.authenticate(request.email(), request.password());

        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.create(sessionService.open(user)));
        return tokenService.issueAccess(user);
    }
}
