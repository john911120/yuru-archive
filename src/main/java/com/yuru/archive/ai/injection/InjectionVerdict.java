package com.yuru.archive.ai.injection;

// 判定結果。reason は管理者確認用の短い説明（DB の reason 列は255文字まで）。
public record InjectionVerdict(InjectionStatus status, String reason) {
	
	static final int MAX_REASON_LENGTH = 255;

	public InjectionVerdict {
		if(status == null) {
			status = InjectionStatus.UNCHECKED;
		}
		if(reason != null && reason.length() > MAX_REASON_LENGTH) {
			reason = reason.substring(0, MAX_REASON_LENGTH);
		}
	}
	
	public static InjectionVerdict unchecked(String reason) {
		return new InjectionVerdict(InjectionStatus.UNCHECKED, reason);
	}
}
