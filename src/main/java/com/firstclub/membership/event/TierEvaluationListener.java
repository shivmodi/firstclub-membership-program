package com.firstclub.membership.event;

import com.firstclub.membership.service.TierEvaluationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * CONCURRENCY / DECOUPLING:
 * Tier evaluation runs asynchronously on a separate thread pool so the
 * caller (order service / API) is never blocked by it.
 *
 * @TransactionalEventListener(AFTER_COMMIT) ensures we only evaluate after the
 * triggering transaction has committed — no phantom reads of uncommitted state.
 *
 * At higher scale, replace this in-process listener with a Kafka consumer:
 *   OrderPlaced topic -> TierEvaluationConsumer. The service stays identical.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TierEvaluationListener {

    private final TierEvaluationService tierEvaluationService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderPlaced(OrderPlacedEvent event) {
        log.info("Async tier evaluation triggered for user {}", event.userId());
        try {
            tierEvaluationService.evaluateAndApply(event.userId());
        } catch (Exception ex) {
            // Never let evaluation failure bubble up — it's a background concern.
            log.error("Tier evaluation failed for user {}: {}", event.userId(), ex.getMessage());
        }
    }
}
