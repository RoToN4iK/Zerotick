package me.roton.zerotick.wallet.deposit;

import jakarta.validation.Valid;
import me.roton.zerotick.wallet.WalletService;
import me.roton.zerotick.wallet.view.WalletResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminDepositController {
    private final WalletService walletService;

    public AdminDepositController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping("/api/admin/users/{id}/deposit")
    WalletResponse adminDeposit(@Valid @RequestBody DepositRequest request, @PathVariable Long id) {
        walletService.adminDeposit(id, request.amount());

        return walletService.get(id);
    }
}
