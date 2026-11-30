package com.yuru.archive.ai.injection;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
 
import com.yuru.archive.ai.AiProperties;
 
/*
  InjectionCheckRateLimiter の単体テスト（2026-11 追加・8段階）。
 */
class InjectionCheckRateLimiterTest {
 
    private static InjectionCheckRateLimiter limiter(int limit) {
        return new InjectionCheckRateLimiter(new AiProperties("m", "m",
                new AiProperties.InjectionCheck(true, 200, null, Duration.ofSeconds(15), 20000, limit, Duration.ofHours(1))));
    }
 
    @Test
    void allowsUpToLimitPerUser() {
        InjectionCheckRateLimiter limiter = limiter(2);
 
        assertThat(limiter.tryAcquire(1L)).isTrue();
        assertThat(limiter.tryAcquire(1L)).isTrue();
        assertThat(limiter.tryAcquire(1L)).isFalse();
    }
 
    @Test
    void countsUsersSeparately() {
        InjectionCheckRateLimiter limiter = limiter(1);
 
        assertThat(limiter.tryAcquire(1L)).isTrue();
        assertThat(limiter.tryAcquire(2L)).isTrue();
        assertThat(limiter.tryAcquire(1L)).isFalse();
    }
 
    @Test
    void nullUserIdSharesOneCounter() {
        InjectionCheckRateLimiter limiter = limiter(1);
 
        assertThat(limiter.tryAcquire(null)).isTrue();
        assertThat(limiter.tryAcquire(null)).isFalse();
    }
}