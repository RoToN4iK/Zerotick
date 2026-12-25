package me.roton.zerotick.lot.payment;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.catalog.CatalogService;
import me.roton.zerotick.lot.catalog.LotDetails;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class PaymentService {
    private final LotRepository lots;
    private final WalletService walletService;
    private final CatalogService catalogService;

    public PaymentService(LotRepository lots, WalletService walletService, CatalogService catalogService) {
        this.lots = lots;
        this.walletService = walletService;
        this.catalogService = catalogService;
    }

    @Transactional
    public LotDetails pay(Long buyerId, Long lotId) {
        Optional<Lot> lot = lots.findForUpdate(lotId);

        if (lot.isEmpty() || !lot.get().getLeaderId().equals(buyerId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        lot.get().moveTo(LotStatus.PAID);
        walletService.capture(buyerId, lotId, lot.get().getCurrentBid());

        return catalogService.get(lotId);
    }
}
