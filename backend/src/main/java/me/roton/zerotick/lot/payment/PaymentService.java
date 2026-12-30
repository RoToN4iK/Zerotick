package me.roton.zerotick.lot.payment;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.catalog.CatalogService;
import me.roton.zerotick.lot.catalog.LotDetails;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class PaymentService {
    private final LotRepository lots;
    private final WalletService walletService;
    private final CatalogService catalogService;
    private final ApplicationEventPublisher eventPublisher;

    public PaymentService(LotRepository lots, WalletService walletService, CatalogService catalogService, ApplicationEventPublisher eventPublisher) {
        this.lots = lots;
        this.walletService = walletService;
        this.catalogService = catalogService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public LotDetails pay(Long buyerId, Long lotId) {
        Optional<Lot> lot = lots.findForUpdate(lotId);

        if (lot.isEmpty() || !buyerId.equals(lot.get().getLeaderId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        lot.get().moveTo(LotStatus.PAID);
        walletService.capture(buyerId, lotId, lot.get().getCurrentBid());
        eventPublisher.publishEvent(new LotPaid(lot.get().getVehicle().getPrimaryDamage(), lot.get().getCurrentBid()));

        return catalogService.get(lotId);
    }
}
