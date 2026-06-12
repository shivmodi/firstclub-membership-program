package com.firstclub.membership;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * FirstClub Membership Program
 *
 * Key architectural decisions:
 * - @EnableRetry: wraps optimistic-lock-conflicted writes with automatic retry
 * - @EnableAsync:  tier evaluation after an order runs off the request thread
 * - @EnableScheduling: daily expiry + renewal cron jobs
 */
@SpringBootApplication
@EnableRetry
@EnableAsync
@EnableScheduling
public class MembershipApplication {
    public static void main(String[] args) {
        SpringApplication.run(MembershipApplication.class, args);
    }
}
