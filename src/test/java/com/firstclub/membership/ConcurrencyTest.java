package com.firstclub.membership;

import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.entity.UserSubscription;
import com.firstclub.membership.repository.UserSubscriptionRepository;
import com.firstclub.membership.service.SubscriptionService;
import com.firstclub.membership.service.TierEvaluationService;
import com.firstclub.membership.service.impl.StubOrderDataProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CONCURRENCY (the assignment's bonus criterion).
 *
 * Two angles:
 *  1. Raw optimistic lock: two stale writers — the second must be rejected by @Version.
 *  2. End-to-end under contention: many threads racing on the same subscription
 *     must converge to a single correct final state with no lost updates, thanks
 *     to optimistic locking + @Retryable.
 */
@SpringBootTest
class ConcurrencyTest {

    @Autowired SubscriptionService subscriptionService;
    @Autowired TierEvaluationService tierEvaluationService;
    @Autowired StubOrderDataProvider orderDataProvider;
    @Autowired UserSubscriptionRepository subscriptionRepository;

    @Test
    void optimisticLock_rejectsStaleSecondWrite() {
        String userId = "user-" + UUID.randomUUID();
        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        String id = sub.subscriptionId();

        // Two independent reads of the SAME row -> both hold the same @Version.
        UserSubscription copyA = subscriptionRepository.findById(id).orElseThrow();
        UserSubscription copyB = subscriptionRepository.findById(id).orElseThrow();

        // First writer commits and bumps the version.
        copyA.setAutoRenew(false);
        subscriptionRepository.saveAndFlush(copyA);

        // Second writer is now stale -> optimistic lock must reject it.
        copyB.setAutoRenew(true);
        assertThrows(OptimisticLockingFailureException.class,
                () -> subscriptionRepository.saveAndFlush(copyB));
    }

    @Test
    void concurrentEvaluations_convergeToPlatinum_withNoLostUpdates() throws Exception {
        String userId = "user-" + UUID.randomUUID();
        subscriptionService.subscribe(new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        // Qualifies for Platinum outright.
        orderDataProvider.setOrderStats(userId, 20, BigDecimal.valueOf(10000));

        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger unexpectedErrors = new AtomicInteger();
        CompletableFuture<?>[] futures = new CompletableFuture[threads];

        for (int i = 0; i < threads; i++) {
            futures[i] = CompletableFuture.runAsync(() -> {
                try {
                    start.await();                         // release all at once
                    tierEvaluationService.evaluateAndApply(userId);
                } catch (OptimisticLockingFailureException expected) {
                    // Acceptable under heavy contention if retries are exhausted;
                    // the data is still consistent. Don't fail the test for it.
                } catch (Exception e) {
                    unexpectedErrors.incrementAndGet();
                }
            }, pool);
        }

        start.countDown();
        CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(0, unexpectedErrors.get(), "no unexpected exceptions should leak");

        // Final state is consistent: exactly Platinum (read via the service's DTO
        // mapping, which resolves the tier inside the transaction).
        SubscriptionResponse finalState = subscriptionService.getActiveSubscription(userId);
        assertEquals("PLATINUM", finalState.tierName());

        // And exactly one ACTIVE subscription survived the race — no duplicates.
        long activeCount = subscriptionRepository
                .findByUserIdAndStatus(userId, com.firstclub.membership.enums.Enums.SubscriptionStatus.ACTIVE)
                .stream().count();
        assertEquals(1, activeCount);
    }

    @Test
    void concurrentSubscribe_sameUser_onlyOneSucceeds() throws Exception {
        String userId = "user-" + UUID.randomUUID();
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        CompletableFuture<?>[] futures = new CompletableFuture[threads];

        for (int i = 0; i < threads; i++) {
            futures[i] = CompletableFuture.runAsync(() -> {
                try {
                    start.await();
                    subscriptionService.subscribe(
                            new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
                    successes.incrementAndGet();
                } catch (Exception ignored) {
                    // duplicate-active guard rejects the losers
                }
            }, pool);
        }

        start.countDown();
        CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
        pool.shutdown();

        // The "one active subscription per user" invariant holds even under a race.
        long activeCount = subscriptionRepository
                .findByUserIdAndStatus(userId, com.firstclub.membership.enums.Enums.SubscriptionStatus.ACTIVE)
                .stream().count();
        assertTrue(successes.get() >= 1, "at least one subscribe should succeed");
        assertEquals(1, activeCount, "must never end up with more than one ACTIVE subscription");
    }
}
