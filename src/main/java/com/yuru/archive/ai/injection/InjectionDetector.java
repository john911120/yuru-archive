package com.yuru.archive.ai.injection;

/**
  投稿がAIシステムを操作しようとしているかを判定する。
  実装は例外を投げず、判定できない場合は UNCHECKED を返すこと。
 */
public interface InjectionDetector {
	// 判定を実際に行う実装かどうか（NoOp なら false）。
	boolean isEnabled();
    // 判定に使うモデル名（記録用）。 
	String modelName();
	
	InjectionVerdict inspect(String title, String content);
}
