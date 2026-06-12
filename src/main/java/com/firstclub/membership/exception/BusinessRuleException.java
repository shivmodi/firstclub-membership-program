package com.firstclub.membership.exception;

/**
 * Thrown when a request violates a domain rule, e.g.:
 *   - subscribing when an active subscription already exists
 *   - upgrading to a tier that is not higher than the current one
 */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
