package me.roton.zerotick.auth;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@SecurityRequirements
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserService userService;
    private final TokenService tokenService;
    private final AuthService authService;

    public AuthController(UserService userService, TokenService tokenService, AuthService authService) {
        this.userService = userService;
        this.tokenService = tokenService;
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.create(request.email(), request.password(), request.displayName(), Role.BUYER);

        return tokenService.issueAccess(user);
    }

    @PostMapping("/login")
    TokenResponse authenticate(@Valid @RequestBody LoginRequest request) {
        User user = authService.authenticate(request.email(), request.password());

        return tokenService.issueAccess(user);
    }
}
