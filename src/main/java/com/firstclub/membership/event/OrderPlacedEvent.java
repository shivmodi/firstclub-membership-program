package com.firstclub.membership.event;

/**
 * Published when an order is placed for a user.
 * The order service calls POST /tier/evaluate which publishes this; an async
 * listener then re-evaluates the user's tier off the request thread.
 *
 * Java record = immutable event payload.
 */
public record OrderPlacedEvent(String userId) {}
