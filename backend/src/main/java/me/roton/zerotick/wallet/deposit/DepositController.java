package me.roton.zerotick.wallet.deposit;

import jakarta.validation.Valid;
import me.roton.zerotick.wallet.WalletService;
import me.roton.zerotick.wallet.view.WalletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class DepositController {
    private final WalletService walletService;

    public DepositController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping("/api/me/wallet/deposit")
    WalletResponse deposit(@Valid @RequestBody DepositRequest request, @AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(Objects.requireNonNull(jwt.getSubject()));

        walletService.selfDeposit(userId, request.amount());
        return walletService.get(userId);
    }
}
