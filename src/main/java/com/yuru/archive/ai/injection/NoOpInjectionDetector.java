package com.yuru.archive.ai.injection;

/**
  判定を行わない実装。APIキーが無い環境（ローカル開発・CI）で使う。
  常に UNCHECKED を返すため、この状態の投稿はAI機能の対象外になる。
 */
public class NoOpInjectionDetector implements InjectionDetector {

	@Override
	public boolean isEnabled() {
		return false;
	}
	
	@Override
	public String modelName() {
		return "none";
	}
	
	@Override
	public InjectionVerdict inspect(String title, String content) {
		return InjectionVerdict.unchecked("判定は無効です");
	}
}
