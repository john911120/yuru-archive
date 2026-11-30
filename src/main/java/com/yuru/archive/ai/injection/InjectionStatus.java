package com.yuru.archive.ai.injection;

/*
  プロンプトインジェクション判定の状態。
  AI機能に渡してよいのは CLEAN だけ。UNCHECKED は「判定していない・判定できなかった」を表す。 
*/
public enum InjectionStatus {
	UNCHECKED,
	CLEAN,
	SUSPICIOUS
}
