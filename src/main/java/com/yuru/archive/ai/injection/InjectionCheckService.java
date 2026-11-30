package com.yuru.archive.ai.injection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.yuru.archive.question.Question;
import com.yuru.archive.question.QuestionRepository;
import com.yuru.archive.util.LogSanitizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
  質問のプロンプトインジェクション判定を行い、結果を保存する。
 
  2026-11 追加
  - 判定（外部API呼び出し）の間は DB トランザクションを持たない。
    最大でタイムアウトまで接続を占有しないよう、読み込みと保存はそれぞれ短いトランザクションで行う。
  - 同じ本文で結論が出ていれば、再判定しない（費用節約）。
  - 判定中に質問が再編集された場合、古い本文の結果では上書きしない。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InjectionCheckService {

	private final QuestionRepository questionRepository;
	private final QuestionInjectionCheckRepository checkRepository;
	private final InjectionDetector detector;
	private final InjectionCheckRateLimiter rateLimiter;

	// 2026-11 追加（7段階）: 管理画面の1ページの件数、checked_model 列の長さ
	static final int ADMIN_PAGE_SIZE = 20;
	static final int CHECKED_MODEL_MAX_LENGTH = 100;

	public boolean isEnabled() {
		return detector.isEnabled();
	}

	public void check(Long questionId, Long userId) {
		if (!detector.isEnabled() || questionId == null) {
			return;
		}

		Optional<Question> found = questionRepository.findById(questionId);
		if (found.isEmpty()) {
			return;
		}
		Question question = found.get();
		String hash = contentHash(question.getSubject(), question.getContent());

		Optional<QuestionInjectionCheck> existing = checkRepository.findById(questionId);
		if (existing.isPresent() && existing.get().isDecidedFor(hash)) {
			return;
		}

		InjectionVerdict verdict;
		String model;
		if (rateLimiter.tryAcquire(userId)) {
			verdict = detector.inspect(question.getSubject(), question.getContent());
			model = detector.modelName();
		} else {
			verdict = InjectionVerdict.unchecked("判定回数の上限に達しました");
			model = null;
		}

		if (!isStillCurrent(questionId, hash)) {
			log.debug("判定中に質問が変更・削除されたため結果を破棄しました: questionId={}", questionId);
			return;
		}
		save(questionId, hash, verdict, model);
		log.info("プロンプトインジェクション判定: questionId={}, status={}", questionId, verdict.status());
	}

	/*
	 * この質問の現在の本文をAI機能に渡してよいか。 判定済み・CLEAN・本文が判定時から変わっていない、の3つを満たす時だけ true。
	 */
	public boolean isCleanForAi(Question question) {
		if (question == null || question.getId() == null) {
			return false;
		}
		String hash = contentHash(question.getSubject(), question.getContent());
		return checkRepository.findById(question.getId())
				.map(check -> check.getStatus() == InjectionStatus.CLEAN && hash.equals(check.getContentHash()))
				.orElse(false);
	}

	// 2026-11 追加（7段階）: 管理画面用。SUSPICIOUS と判定された質問を新しい順に取得する。
	public Page<SuspiciousQuestionView> getSuspiciousList(int page) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), ADMIN_PAGE_SIZE, Sort.by(Sort.Order.desc("checkedAt")));
		Page<QuestionInjectionCheck> checks = checkRepository.findByStatus(InjectionStatus.SUSPICIOUS, pageable);

		Map<Long, String> subjects = new HashMap<>();
		questionRepository.findAllById(checks.map(QuestionInjectionCheck::getQuestionId).getContent())
				.forEach(question -> subjects.put(question.getId(), question.getSubject()));

		return checks.map(check -> new SuspiciousQuestionView(check.getQuestionId(),
				subjects.getOrDefault(check.getQuestionId(), "（削除された質問）"), check.getReason(), check.getCheckedModel(),
				check.getCheckedAt()));
	}

	// 2026-11 追加: 管理画面から削除してよい質問か（現在「要確認」と判定されているか）。
	public boolean isSuspicious(Long questionId) {
		return questionId != null && checkRepository.findById(questionId)
				.map(check -> check.getStatus() == InjectionStatus.SUSPICIOUS)
				.orElse(false);
	}

	/*
	 * 2026-11 追加（7段階）: 管理者が誤判定と確認した質問を CLEAN に戻す。 - SUSPICIOUS
	 * の時だけ変更する（それ以外は何もしない）。 - content_hash はそのまま残すため、質問が後で修正されれば自動的に再判定の対象になる。
	 */
	public boolean markClean(Long questionId, String adminUsername) {
		Optional<QuestionInjectionCheck> found = checkRepository.findById(questionId);
		if (found.isEmpty() || found.get().getStatus() != InjectionStatus.SUSPICIOUS) {
			return false;
		}
		QuestionInjectionCheck check = found.get();
		check.setStatus(InjectionStatus.CLEAN);
		check.setReason("管理者が確認し、問題なしと判断しました");
		check.setCheckedModel(truncate("admin:" + adminUsername, CHECKED_MODEL_MAX_LENGTH));
		check.setCheckedAt(LocalDateTime.now());
		checkRepository.save(check);
		log.info("管理者が判定結果を CLEAN に変更しました: questionId={}, admin={}", questionId, LogSanitizer.clean(adminUsername));
		return true;
	}

	private static String truncate(String value, int maxLength) {
		return value.length() > maxLength ? value.substring(0, maxLength) : value;
	}

	private boolean isStillCurrent(Long questionId, String hash) {
		return questionRepository.findById(questionId)
				.map(current -> hash.equals(contentHash(current.getSubject(), current.getContent()))).orElse(false);
	}

	private void save(Long questionId, String hash, InjectionVerdict verdict, String model) {
		QuestionInjectionCheck check = checkRepository.findById(questionId).orElseGet(() -> {
			QuestionInjectionCheck created = new QuestionInjectionCheck();
			created.setQuestionId(questionId);
			return created;
		});
		check.setStatus(verdict.status());
		check.setReason(verdict.reason());
		check.setContentHash(hash);
		check.setCheckedModel(model);
		check.setCheckedAt(LocalDateTime.now());
		try {
			checkRepository.save(check);
		} catch (DataIntegrityViolationException e) {
			// 同じ質問の判定が同時に保存された、または質問が削除された場合
			log.warn("判定結果を保存できませんでした: questionId={}", questionId);
		}
	}

	// タイトルと本文の SHA-256（16進数64文字）。
	static String contentHash(String title, String content) {
		String source = (title == null ? "" : title) + "\u0000" + (content == null ? "" : content);
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(source.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 が使用できません", e);
		}

	}

}
