package me.roton.zerotick.wallet.view;

import me.roton.zerotick.wallet.WalletService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController

public class WalletController {
    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/api/me/wallet")
    WalletResponse wallet(@AuthenticationPrincipal Jwt jwt) {
        return walletService.get(Long.valueOf(Objects.requireNonNull(jwt.getSubject())));
    }
}
