package com.yuru.archive.ai.injection;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
	  質問ごとのプロンプトインジェクション判定結果（question_injection_check テーブル）。
	 
	  2026-11 追加
	  - 既存の questions テーブルは変更せず、別テーブルに保存する。
	  - 質問1件につき最新の結果を1行だけ持つ。質問削除時は DB の ON DELETE CASCADE で一緒に消える。
	  - content_hash が現在の本文と一致する時だけ、この結果は有効。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "question_injection_check")
public class QuestionInjectionCheck {
	@Id	
	@Column(name = "question_id")
	private Long questionId;
	
	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private InjectionStatus status;
	
	@Column(name = "content_hash", nullable = false, length = 64)
	private String contentHash;
	
	@Column(name = "checked_model", length = 100)
	private String checkedModel;
	
	@Column(name = "reason", length = 255)
	private String reason;
	
	@Column(name = "checked_at", nullable = false)
	private LocalDateTime checkedAt;
	
	//同じ本文に対して、すでに結論（CLEAN / SUSPICIOUS）が出ているか。
	public boolean isDecidedFor(String hash) {
		return hash.equals(contentHash) && status != InjectionStatus.UNCHECKED;
	}
	
}
