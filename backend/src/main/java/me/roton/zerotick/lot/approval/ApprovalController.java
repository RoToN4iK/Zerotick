package me.roton.zerotick.lot.approval;

import me.roton.zerotick.lot.seller.SellerLotResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class ApprovalController {
    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @PostMapping("/api/seller/lots/{id}/approve")
    SellerLotResponse approve(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return approvalService.approve(sellerId(jwt), id);
    }

    @PostMapping("/api/seller/lots/{id}/reject")
    SellerLotResponse reject(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return approvalService.reject(sellerId(jwt), id);
    }

    private static Long sellerId(Jwt jwt) {
        return Long.valueOf(Objects.requireNonNull(jwt.getSubject()));
    }
}
