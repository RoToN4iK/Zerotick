package me.roton.zerotick.auth;

import me.roton.zerotick.common.ApiException;
import me.roton.zerotick.common.ErrorCode;
import me.roton.zerotick.user.User;
import me.roton.zerotick.user.UserRepository;
import me.roton.zerotick.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public User authenticate(String email, String rawPassword) {
        User user = users.findByEmail(UserService.normalizeEmail(email))
            .filter(u -> passwordEncoder.matches(rawPassword, u.getPasswordHash()))
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, "Invalid credentials"));

        if (user.isBlocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.ACCOUNT_BLOCKED, "Account is blocked");
        }

        return user;
    }
}
