package com.yuru.archive.ai;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/*
  AI機能の設定（application.properties の app.ai.*）。
 
  2026-11 追加
  - モデル名はコードに書かず、設定で切り替えられるようにする。
  - 同じAPIキーのまま、用途ごとに別のモデルを指定できる。
 */

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
		@DefaultValue("claude-haiku-5-5") String mainModel,
		@DefaultValue("claude-haiku-5-5") String classifierModel,
		@DefaultValue InjectionCheck injectionCheck
		) {
    /**
     * プロンプトインジェクション判定の設定。
     
      @param enabled        判定を行うかどうか（既定は無効）
      @param maxTokens      判定結果の最大トークン数（判定器が長文を返しても費用が増えないよう小さくする）
      @param temperature    送信する temperature（未設定なら送らない）
      @param timeout        1回の判定のタイムアウト
      @param maxInputChars  判定に送る本文の上限。超えた投稿は判定せず UNCHECKED のままにする
      @param perUserLimit   ユーザー1人あたりの判定回数の上限
      @param perUserWindow  上限を数える期間
     */
	public record InjectionCheck(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("200") int maxTokens,
            Double temperature,
            @DefaultValue("15s") Duration timeout,
            @DefaultValue("20000") int maxInputChars,
            @DefaultValue("30") int perUserLimit,
            @DefaultValue("1h") Duration perUserWindow
			) {}

}
