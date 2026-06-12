package com.firstclub.membership.scheduler;

import com.firstclub.membership.entity.SubscriptionHistory;
import com.firstclub.membership.entity.UserSubscription;
import com.firstclub.membership.enums.Enums.ChangeType;
import com.firstclub.membership.enums.Enums.SubscriptionStatus;
import com.firstclub.membership.repository.SubscriptionHistoryRepository;
import com.firstclub.membership.repository.UserSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Daily sweep that expires subscriptions whose end_date has passed.
 *
 * SCALING NOTE:
 * In a multi-instance deployment, every instance would run this cron. To avoid
 * double-processing, production should either:
 *   - use ShedLock so only one instance runs the job, OR
 *   - use SELECT ... FOR UPDATE SKIP LOCKED to claim rows per instance.
 * For this demo we keep it simple; the README documents the production approach.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExpiryScheduler {

    private final UserSubscriptionRepository subscriptionRepository;
    private final SubscriptionHistoryRepository historyRepository;

    /** Runs every day at 02:00. cron = sec min hour day month weekday */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void expireSubscriptions() {
        List<UserSubscription> expired = subscriptionRepository.findExpiredActiveSubscriptions();
        if (expired.isEmpty()) {
            return;
        }
        log.info("Expiring {} subscriptions past their end date", expired.size());
        for (UserSubscription sub : expired) {
            sub.setStatus(SubscriptionStatus.EXPIRED);
            subscriptionRepository.save(sub);

            historyRepository.save(SubscriptionHistory.builder()
                    .id(UUID.randomUUID().toString())
                    .subscription(sub)
                    .changeType(ChangeType.EXPIRED)
                    .fromTier(sub.getTier())
                    .toTier(sub.getTier())
                    .fromPlan(sub.getPlan())
                    .toPlan(sub.getPlan())
                    .changedBy("SYSTEM")
                    .notes("Subscription expired at end of term")
                    .build());
        }
    }
}
