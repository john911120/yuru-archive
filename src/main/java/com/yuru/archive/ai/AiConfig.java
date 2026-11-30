package com.yuru.archive.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import com.yuru.archive.ai.injection.ClaudeInjectionDetector;
import com.yuru.archive.ai.injection.InjectionDetector;
import com.yuru.archive.ai.injection.NoOpInjectionDetector;

import lombok.extern.slf4j.Slf4j;

/*
  AI機能の Bean 定義。
 
  2026-11 追加
  - 判定が有効で、ChatModel（AI_CHAT_MODEL=anthropic）とAPIキーが揃った時だけ Claude で判定する。
  - どれか1つでも欠けていれば NoOp 実装を使う。ローカル開発や CI はAPIキー無しでそのまま動く。
 */

@Slf4j
@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {
	
    @Bean
    public InjectionDetector injectionDetector(
            ObjectProvider<ChatModel> chatModelProvider,
            AiProperties properties,
            @Value("${spring.ai.anthropic.api-key:}") String apiKey) {
 
        if (!properties.injectionCheck().enabled()) {
            log.info("プロンプトインジェクション判定は無効です（app.ai.injection-check.enabled=false）");
            return new NoOpInjectionDetector();
        }
 
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        if (chatModel == null || !StringUtils.hasText(apiKey)) {
            log.warn("プロンプトインジェクション判定が有効ですが、ChatModel またはAPIキーが無いため無効にします"
                    + "（AI_CHAT_MODEL=anthropic と ANTHROPIC_API_KEY を確認してください）");
            return new NoOpInjectionDetector();
        }
 
        log.info("プロンプトインジェクション判定を有効にしました: model={}", properties.classifierModel());
        // 判定専用の ChatClient。メイン機能の ChatClient とは設定を共有しない
        return new ClaudeInjectionDetector(ChatClient.create(chatModel), properties);
    }

}
