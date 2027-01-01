package me.roton.zerotick.demo.bot;

import jakarta.annotation.PreDestroy;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.lane.engine.LaneEvent;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.approval.ApprovalService;
import me.roton.zerotick.lot.payment.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@ConditionalOnBooleanProperty("zerotick.demo.enabled")
public class BotSeller {
    private static final Logger log = LoggerFactory.getLogger(BotSeller.class);
    private final BotProperties props;
    private final BotAccounts accounts;
    private final ApprovalService approvalService;
    private final PaymentService paymentService;
    private final LaneTimer timer;

    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    public BotSeller(
        BotProperties props, BotAccounts accounts, ApprovalService approvalService,
        PaymentService paymentService, LaneTimer timer
    ) {
        this.props = props;
        this.accounts = accounts;
        this.approvalService = approvalService;
        this.paymentService = paymentService;
        this.timer = timer;
    }

    @EventListener
    void onLotClosed(LaneEvent.LotClosed event) {
        if (event.status() == LotStatus.ON_APPROVAL) {
            timer.schedule(props.seller().answers(), () -> threads.execute(() -> answer(event.lot())));
        }
    }

    private void answer(LiveLot lot) {
        try {
            BigDecimal enough = lot.reservePrice().multiply(props.seller().accepts());

            if (lot.currentBid().compareTo(enough) < 0) {
                approvalService.reject(lot.sellerId(), lot.id());
                return;
            }

            approvalService.approve(lot.sellerId(), lot.id());

            if (accounts.all().containsKey(lot.leaderId())) {
                paymentService.pay(lot.leaderId(), lot.id());
            }
        } catch (ApiException e) {
            log.debug("Seller was refused: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.warn("Seller failed on lot {}", lot.id(), e);
        }
    }

    @PreDestroy
    void stop() {
        threads.shutdownNow();
    }
}
