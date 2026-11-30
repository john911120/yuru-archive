package com.yuru.archive.ai.injection;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.yuru.archive.question.QuestionContentChangedEvent;

import lombok.extern.slf4j.Slf4j;

/*
  質問の作成・修正後に、プロンプトインジェクション判定を別スレッドで実行する。
 
  2026-11 追加
  - 投稿のトランザクションがコミットされた後に実行する（未保存の内容を読まないため）。
  - 判定は外部APIを呼ぶため、投稿画面の応答を待たせないよう専用スレッドで行う。
  - @EnableAsync は使わず、このクラス専用の小さなスレッドプールを持つ。
    アプリ全体の非同期設定（Spring Boot 既定の Executor）に影響を与えないため。
  - キューが一杯の時は捨てる。その質問は UNCHECKED のまま（AI機能の対象外）になるだけなので安全。
 */

@Slf4j
@Component
public class InjectionCheckListener implements DisposableBean {

	static final int CORE_POOL_SIZE = 1;
	static final int MAX_POOL_SIZE = 2;
	static final int QUEUE_CAPACITY = 100;

	private final InjectionCheckService injectionCheckService;
	private final ThreadPoolTaskExecutor executor;

	public InjectionCheckListener(InjectionCheckService injectionCheckService) {
		this.injectionCheckService = injectionCheckService;
		this.executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(CORE_POOL_SIZE);
		executor.setMaxPoolSize(MAX_POOL_SIZE);
		executor.setQueueCapacity(QUEUE_CAPACITY);
		executor.setThreadNamePrefix("injection-check-");
		executor.setRejectedExecutionHandler((task, pool) -> log.warn("プロンプトインジェクション判定のキューが一杯のため破棄します"));
		executor.initialize();
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onQuestionContentChanged(QuestionContentChangedEvent event) {
		if (!injectionCheckService.isEnabled()) {
			return;
		}
		executor.execute(() -> {
			try {
				injectionCheckService.check(event.questionId(), event.userId());
			} catch (RuntimeException e) {
				log.warn("プロンプトインジェクション判定で予期しないエラー: questionId={}, error={}", event.questionId(),
						e.getClass().getSimpleName());
			}
		});
	}

	@Override
	public void destroy() {
		executor.shutdown();
	}

}
