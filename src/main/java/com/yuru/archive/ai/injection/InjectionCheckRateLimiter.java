package com.yuru.archive.ai.injection;

import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
 
import org.springframework.stereotype.Component;
 
import com.github.benmanes.caffeine.cache.Caffeine;
import com.yuru.archive.ai.AiProperties;
 
/*
  ユーザー単位の判定回数制限。
 
  2026-11 追加
  - 投稿・修正を繰り返して API 費用を増やされないようにする。
  - LoginAttemptService と同じく、件数上限・有効期限付きの Caffeine キャッシュで数える。
    期間は最初の判定から数える（期間が過ぎるとカウンターごと消える）。
 */
@Component
public class InjectionCheckRateLimiter {

	static final long MAX_TRACKED_USERS = 100_000;
	// userId が無い投稿（テストデータ等）はまとめて1つのキーで数える。
	static final long ANONYMOUS_KEY = 0L;
	
	private final int limit;
	private final ConcurrentMap<Long, AtomicInteger> counters;
	
	public InjectionCheckRateLimiter(AiProperties properties) {
		AiProperties.InjectionCheck config = properties.injectionCheck();
		this.limit = config.perUserLimit();
		this.counters = Caffeine.newBuilder()
				.maximumSize(MAX_TRACKED_USERS)
				.expireAfterWrite(config.perUserWindow())
				.<Long, AtomicInteger>build()
				.asMap();
	}
	
	// 判定してよければ true。上限を超えていれば false。
	public boolean tryAcquire(Long userId) {
		long key = userId == null ? ANONYMOUS_KEY : userId;
		return counters.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet() <= limit;
	}
	
}
