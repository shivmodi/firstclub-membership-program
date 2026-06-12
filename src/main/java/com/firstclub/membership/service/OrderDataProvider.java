package com.firstclub.membership.service;

import java.math.BigDecimal;

/**
 * Abstraction over the external Order domain.
 *
 * In a real system this would call the Order microservice (REST/gRPC) or a
 * read-replica. We hide it behind an interface so:
 *   - tier strategies depend on an abstraction, not a concrete client
 *   - the demo can ship a stub implementation
 *   - it can be swapped for a Kafka-fed projection later with zero strategy changes
 */
public interface OrderDataProvider {

    /** Number of orders placed by the user within the trailing window. */
    long getOrderCount(String userId, int periodDays);

    /** Total spend by the user within the trailing window. */
    BigDecimal getTotalSpend(String userId, int periodDays);

    /** Whether the user belongs to the named cohort. */
    boolean isUserInCohort(String userId, String cohortKey);
}
