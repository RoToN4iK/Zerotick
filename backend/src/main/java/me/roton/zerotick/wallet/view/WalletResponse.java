package me.roton.zerotick.wallet.view;

import java.math.BigDecimal;
import java.util.List;

public record WalletResponse(
    BigDecimal deposit,
    BigDecimal buyingPower,
    BigDecimal reserved,
    BigDecimal available,
    BigDecimal selfDepositRemaining,
    List<LedgerEntryResponse> recentEntries
) { }
