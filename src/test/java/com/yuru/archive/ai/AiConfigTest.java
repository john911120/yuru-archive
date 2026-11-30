package com.yuru.archive.ai;

import static org.assertj.core.api.Assertions.assertThat;
 
import org.junit.jupiter.api.Test;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
 
import com.yuru.archive.ai.injection.ClaudeInjectionDetector;
import com.yuru.archive.ai.injection.InjectionDetector;
import com.yuru.archive.ai.injection.NoOpInjectionDetector;
 
/*
  AiConfig の単体テスト（2026-11 追加・8段階）。
  設定の組み合わせによって、どちらの判定器が使われるかを確認する（APIは呼ばない）。
 */
class AiConfigTest {
 
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ToolCallingAutoConfiguration.class, AnthropicChatAutoConfiguration.class))
            .withUserConfiguration(AiConfig.class);
 
    @Test
    void defaultIsNoOp() {
        runner.withPropertyValues("spring.ai.model.chat=none").run(context ->
                assertThat(context.getBean(InjectionDetector.class)).isInstanceOf(NoOpInjectionDetector.class));
    }
 
    @Test
    void enabledWithoutChatModelIsNoOp() {
        runner.withPropertyValues("spring.ai.model.chat=none", "app.ai.injection-check.enabled=true").run(context ->
                assertThat(context.getBean(InjectionDetector.class)).isInstanceOf(NoOpInjectionDetector.class));
    }
 
    @Test
    void enabledWithoutApiKeyIsNoOp() {
        runner.withPropertyValues("spring.ai.model.chat=anthropic", "spring.ai.anthropic.api-key=",
                "app.ai.injection-check.enabled=true").run(context ->
                assertThat(context.getBean(InjectionDetector.class)).isInstanceOf(NoOpInjectionDetector.class));
    }
 
    @Test
    void enabledWithChatModelAndApiKeyUsesClaude() {
        runner.withPropertyValues("spring.ai.model.chat=anthropic", "spring.ai.anthropic.api-key=test-key",
                "app.ai.injection-check.enabled=true").run(context -> {
                    InjectionDetector detector = context.getBean(InjectionDetector.class);
                    assertThat(detector).isInstanceOf(ClaudeInjectionDetector.class);
                    assertThat(detector.modelName()).isEqualTo("claude-haiku-5-5");
                });
    }
}