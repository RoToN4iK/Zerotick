package me.roton.zerotick.lot.payment;

import me.roton.zerotick.lot.catalog.LotDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/api/lots/{id}/pay")
    LotDetails pay(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return paymentService.pay(buyerId(jwt), id);
    }

    private static Long buyerId(Jwt jwt) {
        return Long.valueOf(Objects.requireNonNull(jwt.getSubject()));
    }
}
