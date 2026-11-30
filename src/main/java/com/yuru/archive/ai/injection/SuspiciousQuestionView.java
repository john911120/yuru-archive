package com.yuru.archive.ai.injection;

import java.time.LocalDateTime;

/*
	管理画面（7段階）の一覧1行分。
	エンティティを画面に直接渡さず、表示に必要な項目だけを持つ。
*/
public record SuspiciousQuestionView(Long questionId, String subject, String reason, String checkedModel, LocalDateTime checkedAt) {}
