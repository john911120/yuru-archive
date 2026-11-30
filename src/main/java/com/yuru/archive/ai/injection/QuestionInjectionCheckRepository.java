package com.yuru.archive.ai.injection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionInjectionCheckRepository extends JpaRepository<QuestionInjectionCheck, Long> {
	
	// 管理画面で状態ごとの一覧を取得する
	Page<QuestionInjectionCheck> findByStatus(InjectionStatus status, Pageable pageable);

}
