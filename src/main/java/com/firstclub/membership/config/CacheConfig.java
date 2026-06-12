package com.firstclub.membership.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Enables Spring's caching abstraction.
 *
 * Uses the default in-memory ConcurrentMapCacheManager for the demo.
 * For production, add spring-boot-starter-data-redis and a RedisCacheManager
 * bean here — no service code changes required (the @Cacheable annotations stay).
 */
@Configuration
@EnableCaching
public class CacheConfig {
}
