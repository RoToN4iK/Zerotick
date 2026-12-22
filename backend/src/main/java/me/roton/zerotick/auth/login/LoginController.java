package me.roton.zerotick.auth.login;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import me.roton.zerotick.auth.token.TokenResponse;
import me.roton.zerotick.auth.token.TokenService;
import me.roton.zerotick.user.User;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirements
@RestController
public class LoginController {
    private final LoginService loginService;
    private final TokenService tokenService;

    public LoginController(LoginService loginService, TokenService tokenService) {
        this.loginService = loginService;
        this.tokenService = tokenService;
    }

    @PostMapping("/api/auth/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        User user = loginService.authenticate(request.email(), request.password());

        return tokenService.issueAccess(user);
    }
}
