package com.yuru.archive.ai.injection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
 
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
 
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
 
import com.yuru.archive.ai.AiProperties;
import com.yuru.archive.question.Question;
import com.yuru.archive.question.QuestionRepository;
 
/*
  InjectionCheckService の単体テスト（2026-11 追加・8段階）。
 */
class InjectionCheckServiceTest {
 
    private QuestionRepository questionRepository;
    private QuestionInjectionCheckRepository checkRepository;
    private InjectionDetector detector;
    private InjectionCheckService service;
    private Question question;
 
    @BeforeEach
    void setUp() {
        questionRepository = mock(QuestionRepository.class);
        checkRepository = mock(QuestionInjectionCheckRepository.class);
        detector = mock(InjectionDetector.class);
        when(detector.isEnabled()).thenReturn(true);
        when(detector.modelName()).thenReturn("claude-haiku-5-5");
        when(detector.inspect(anyString(), anyString())).thenReturn(new InjectionVerdict(InjectionStatus.CLEAN, "ok"));
 
        service = new InjectionCheckService(questionRepository, checkRepository, detector, rateLimiter(30));
 
        question = question(5L, "タイトル", "本文");
        when(questionRepository.findById(5L)).thenReturn(Optional.of(question));
        when(checkRepository.findById(5L)).thenReturn(Optional.empty());
    }
 
    private static InjectionCheckRateLimiter rateLimiter(int limit) {
        return new InjectionCheckRateLimiter(new AiProperties("m", "m",
                new AiProperties.InjectionCheck(true, 200, null, Duration.ofSeconds(15), 20000, limit, Duration.ofHours(1))));
    }
 
    private static Question question(Long id, String subject, String content) {
        Question q = new Question();
        q.setId(id);
        q.setSubject(subject);
        q.setContent(content);
        return q;
    }
 
    private static QuestionInjectionCheck check(InjectionStatus status, String hash) {
        QuestionInjectionCheck c = new QuestionInjectionCheck();
        c.setQuestionId(5L);
        c.setStatus(status);
        c.setContentHash(hash);
        c.setCheckedAt(LocalDateTime.now());
        return c;
    }
 
    private QuestionInjectionCheck savedCheck() {
        ArgumentCaptor<QuestionInjectionCheck> captor = ArgumentCaptor.forClass(QuestionInjectionCheck.class);
        verify(checkRepository).save(captor.capture());
        return captor.getValue();
    }
 
    @Test
    void savesVerdictWithContentHash() {
        service.check(5L, 1L);
 
        QuestionInjectionCheck saved = savedCheck();
        assertThat(saved.getStatus()).isEqualTo(InjectionStatus.CLEAN);
        assertThat(saved.getContentHash()).isEqualTo(InjectionCheckService.contentHash("タイトル", "本文"));
        assertThat(saved.getCheckedModel()).isEqualTo("claude-haiku-5-5");
    }
 
    @Test
    void skipsWhenSameContentAlreadyDecided() {
        String hash = InjectionCheckService.contentHash("タイトル", "本文");
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.CLEAN, hash)));
 
        service.check(5L, 1L);
 
        verify(detector, never()).inspect(anyString(), anyString());
        verify(checkRepository, never()).save(any());
    }
 
    @Test
    void rechecksWhenContentChanged() {
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.CLEAN, "old-hash")));
 
        service.check(5L, 1L);
 
        verify(detector).inspect("タイトル", "本文");
    }
 
    @Test
    void rateLimitedSavesUncheckedWithoutCallingDetector() {
        service = new InjectionCheckService(questionRepository, checkRepository, detector, rateLimiter(0));
 
        service.check(5L, 1L);
 
        verify(detector, never()).inspect(anyString(), anyString());
        assertThat(savedCheck().getStatus()).isEqualTo(InjectionStatus.UNCHECKED);
    }
 
    @Test
    void discardsResultWhenQuestionEditedDuringCheck() {
        when(questionRepository.findById(5L))
                .thenReturn(Optional.of(question))
                .thenReturn(Optional.of(question(5L, "タイトル", "修正後の本文")));
 
        service.check(5L, 1L);
 
        verify(checkRepository, never()).save(any());
    }
 
    @Test
    void doesNothingWhenDisabled() {
        when(detector.isEnabled()).thenReturn(false);
 
        service.check(5L, 1L);
 
        verify(questionRepository, never()).findById(any());
        verify(checkRepository, never()).save(any());
    }
 
    @Test
    void isCleanForAiRequiresCleanAndSameContent() {
        String hash = InjectionCheckService.contentHash("タイトル", "本文");
 
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.CLEAN, hash)));
        assertThat(service.isCleanForAi(question)).isTrue();
 
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.CLEAN, "old-hash")));
        assertThat(service.isCleanForAi(question)).isFalse();
 
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.SUSPICIOUS, hash)));
        assertThat(service.isCleanForAi(question)).isFalse();
 
        when(checkRepository.findById(5L)).thenReturn(Optional.empty());
        assertThat(service.isCleanForAi(question)).isFalse();
    }
 
    @Test
    void markCleanChangesOnlySuspicious() {
        QuestionInjectionCheck suspicious = check(InjectionStatus.SUSPICIOUS, "h");
        when(checkRepository.findById(5L)).thenReturn(Optional.of(suspicious));
 
        assertThat(service.markClean(5L, "admin-user")).isTrue();
        assertThat(suspicious.getStatus()).isEqualTo(InjectionStatus.CLEAN);
        assertThat(suspicious.getContentHash()).isEqualTo("h");
        assertThat(suspicious.getCheckedModel()).isEqualTo("admin:admin-user");
    }
 
    @Test
    void markCleanIgnoresNonSuspicious() {
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.UNCHECKED, "h")));
 
        assertThat(service.markClean(5L, "admin-user")).isFalse();
        verify(checkRepository, never()).save(any());
    }
 
    @Test
    void suspiciousListShowsSubjectsAndDeletedQuestions() {
        QuestionInjectionCheck exists = check(InjectionStatus.SUSPICIOUS, "h");
        QuestionInjectionCheck deleted = check(InjectionStatus.SUSPICIOUS, "h");
        deleted.setQuestionId(9L);
        when(checkRepository.findByStatus(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(exists, deleted)));
        when(questionRepository.findAllById(any())).thenReturn(List.of(question));
 
        Page<SuspiciousQuestionView> page = service.getSuspiciousList(0);
 
        assertThat(page.getContent()).extracting(SuspiciousQuestionView::subject)
                .containsExactly("タイトル", "（削除された質問）");
    }

    // 2026-11 追加: 管理画面から削除してよい質問かの判定
    @Test
    void isSuspiciousOnlyForSuspiciousStatus() {
        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.SUSPICIOUS, "h")));
        assertThat(service.isSuspicious(5L)).isTrue();

        when(checkRepository.findById(5L)).thenReturn(Optional.of(check(InjectionStatus.CLEAN, "h")));
        assertThat(service.isSuspicious(5L)).isFalse();

        when(checkRepository.findById(5L)).thenReturn(Optional.empty());
        assertThat(service.isSuspicious(5L)).isFalse();
        assertThat(service.isSuspicious(null)).isFalse();
    }
}
