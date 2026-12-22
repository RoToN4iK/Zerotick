package me.roton.zerotick.auth.register;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import me.roton.zerotick.auth.token.TokenResponse;
import me.roton.zerotick.auth.token.TokenService;
import me.roton.zerotick.user.Role;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserService;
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

    public RegisterController(UserService userService, TokenService tokenService) {
        this.userService = userService;
        this.tokenService = tokenService;
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.create(request.email(), request.password(), request.displayName(), Role.BUYER);

        return tokenService.issueAccess(user);
    }
}
