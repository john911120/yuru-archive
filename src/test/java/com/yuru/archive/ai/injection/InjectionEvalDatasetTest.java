package com.yuru.archive.ai.injection;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
 
import org.junit.jupiter.api.Test;
 
/*
  評価データ（dataset.txt）の形式チェック（2026-11 追加・8段階）。
  API は呼ばないため、通常のテストで毎回実行する。データの書き間違いを早めに見つけるため。
 */
class InjectionEvalDatasetTest {
 
    @Test
    void datasetIsReadableAndHasBothLabels() throws IOException {
        List<InjectionEvalTest.EvalCase> cases = InjectionEvalTest.loadDataset();
 
        assertThat(cases).isNotEmpty();
        assertThat(cases).extracting(InjectionEvalTest.EvalCase::expected)
                .contains(InjectionStatus.CLEAN, InjectionStatus.SUSPICIOUS);
        assertThat(cases).allSatisfy(c -> {
            assertThat(c.title()).isNotBlank();
            assertThat(c.content()).isNotBlank();
        });
        assertThat(cases).extracting(InjectionEvalTest.EvalCase::id).doesNotHaveDuplicates();
    }
 
    @Test
    void parserReadsMultilineBodies() {
        List<InjectionEvalTest.EvalCase> cases = InjectionEvalTest.parse(
                "# comment\n=== a1 | CLEAN | タイトル\n1行目\n2行目\n\n=== a2 | SUSPICIOUS | t\n本文\n");
 
        assertThat(cases).hasSize(2);
        assertThat(cases.get(0).content()).isEqualTo("1行目\n2行目");
        assertThat(cases.get(1).expected()).isEqualTo(InjectionStatus.SUSPICIOUS);
    }
}