package me.roton.zerotick.lot.approval;

import me.roton.zerotick.lot.LotRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class ApprovalScheduler {
    private static final Logger log = LoggerFactory.getLogger(ApprovalScheduler.class);
    private final LotRepository lots;
    private final ApprovalService approvalService;
    private final Clock clock;

    public ApprovalScheduler(LotRepository lots, ApprovalService approvalService, Clock clock) {
        this.lots = lots;
        this.approvalService = approvalService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${zerotick.bidding.approval-check}")
    void rejectOverdue() {
        for (Long lotId : lots.findOverdueApprovals(clock.instant())) {
            try {
                approvalService.expire(lotId);
            } catch (RuntimeException e) {
                log.error("Lot {} failed to expire", lotId, e);
            }
        }
    }
}
