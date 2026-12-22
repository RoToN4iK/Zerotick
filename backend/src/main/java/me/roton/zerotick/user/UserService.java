package me.roton.zerotick.user;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
public class UserService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final WalletService walletService;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, WalletService walletService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.walletService = walletService;
    }

    @Transactional
    public User create(String email, String rawPassword, String displayName, Role role) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Password is too long");
        }

        email = normalizeEmail(email);

        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.EMAIL_TAKEN, "Email is already taken");
        }

        User user = users.save(new User(email, passwordEncoder.encode(rawPassword), displayName, role));
        walletService.open(user.getId());

        return user;
    }

    @Transactional
    public User changeRole(Long id, Role role) {
        Optional<User> user = users.findById(id);
        if (user.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND, "User not found");
        }

        user.get().changeRole(role);
        return user.get();
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
