package com.yuru.archive.ai.injection;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.yuru.archive.question.QuestionContentChangedEvent;

/*
 InjectionCheckListener の単体テスト（2026-11 追加・8段階）。
 コミット後イベントの仕組み自体は Spring の機能のため、ここでは「別スレッドで判定を呼ぶか」だけを確認する。
*/
class InjectionCheckListenerTest {

   private InjectionCheckListener listener;

   @AfterEach
   void tearDown() {
       if (listener != null) {
           listener.destroy();
       }
   }

   @Test
   void runsCheckInBackgroundWhenEnabled() {
       InjectionCheckService service = mock(InjectionCheckService.class);
       when(service.isEnabled()).thenReturn(true);
       listener = new InjectionCheckListener(service);

       listener.onQuestionContentChanged(new QuestionContentChangedEvent(5L, 1L));

       verify(service, timeout(2000)).check(5L, 1L);
   }

   @Test
   void doesNothingWhenDisabled() {
       InjectionCheckService service = mock(InjectionCheckService.class);
       when(service.isEnabled()).thenReturn(false);
       listener = new InjectionCheckListener(service);

       listener.onQuestionContentChanged(new QuestionContentChangedEvent(5L, 1L));

       verify(service, after(300).never()).check(any(), any());
   }
}