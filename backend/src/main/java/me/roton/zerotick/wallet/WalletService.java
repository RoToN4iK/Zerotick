package me.roton.zerotick.wallet;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.wallet.ledger.DepositSource;
import me.roton.zerotick.wallet.ledger.LedgerEntry;
import me.roton.zerotick.wallet.ledger.LedgerRepository;
import me.roton.zerotick.wallet.view.LedgerEntryResponse;
import me.roton.zerotick.wallet.view.WalletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@EnableConfigurationProperties(WalletProperties.class)
public class WalletService {
    private final WalletRepository wallets;
    private final LedgerRepository ledger;
    private final WalletProperties props;

    public WalletService(WalletRepository wallets, LedgerRepository ledger, WalletProperties props) {
        this.wallets = wallets;
        this.ledger = ledger;
        this.props = props;
    }

    @Transactional
    public void open(Long userId) {
        wallets.save(new Wallet(userId, props.signupDeposit()));
        ledger.save(LedgerEntry.deposit(userId, DepositSource.SIGNUP, props.signupDeposit()));
    }

    @Transactional(readOnly = true)
    public WalletResponse get(Long userId) {
        Optional<Wallet> wallet = wallets.findById(userId);
        if (wallet.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND, "User not found");
        }

        BigDecimal buyingPower = wallet.get().getDeposit().multiply(props.buyingPowerMultiplier());
        BigDecimal available = buyingPower.subtract(wallet.get().getReserved());
        BigDecimal selfDepositRemaining = props.selfDepositLimit().subtract(wallet.get().getSelfDeposited());

        List<LedgerEntryResponse> entries = ledger.findTop20ByUserIdOrderByIdDesc(userId).stream()
            .map(LedgerEntryResponse::from)
            .toList();

        return new WalletResponse(
            wallet.get().getDeposit(),
            buyingPower,
            wallet.get().getReserved(),
            available,
            selfDepositRemaining,
            entries
        );
    }

    @Transactional
    public void selfDeposit(Long userId, BigDecimal amount) {
        if (props.selfDepositSteps().stream().noneMatch(step -> step.compareTo(amount) == 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_DEPOSIT_AMOUNT, "Invalid deposit amount");
        }

        if (wallets.addSelfDeposit(userId, amount, props.selfDepositLimit()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.SELF_DEPOSIT_LIMIT_REACHED, "Deposit limit reached");
        }

        ledger.save(LedgerEntry.deposit(userId, DepositSource.SELF, amount));
    }

    @Transactional
    public void adminDeposit(Long userId, BigDecimal amount) {
        if (wallets.addDeposit(userId, amount) == 0 ) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND, "User not found");
        }

        ledger.save(LedgerEntry.deposit(userId, DepositSource.ADMIN, amount));
    }

    @Transactional
    public void reserve(Long userId, Long lotId, BigDecimal amount) {
        if (wallets.reserve(userId, amount, props.buyingPowerMultiplier()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.INSUFFICIENT_BUYING_POWER, "Insufficient buying power");
        }

        ledger.save(LedgerEntry.reserve(userId, lotId, amount));
    }

    @Transactional
    public void release(Long userId, Long lotId, BigDecimal amount) {
        wallets.release(userId, amount);
        ledger.save(LedgerEntry.release(userId, lotId, amount));
    }

    @Transactional
    public void capture(Long userId, Long lotId, BigDecimal amount) {
        wallets.release(userId, amount);
        ledger.save(LedgerEntry.capture(userId, lotId, amount));
    }

    @Transactional
    public Map<Long, BigDecimal> lockAvailable(Collection<Long> userIds) {
        Map<Long, BigDecimal> available = new HashMap<>();

        for (Wallet wallet : wallets.findForUpdate(userIds)) {
            BigDecimal buyingPower = wallet.getDeposit().multiply(props.buyingPowerMultiplier());
            available.put(wallet.getUserId(), buyingPower.subtract(wallet.getReserved()));
        }

        return available;
    }
}
