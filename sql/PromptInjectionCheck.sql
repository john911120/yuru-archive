/*
 プロンプトインジェクション判定結果を保存するテーブル（2026-11 追加）
 既存の questions テーブルは変更しません。
 質問1件につき最新の判定結果を1行だけ保持し、質問が削除されると一緒に削除されます。
 ddl-auto=none のため、アプリのデプロイ前にこの SQL を手動で実行してください。
*/
/*
 	question_injection_check
 	question_id : 質問ID
 	status : 判定状態
 	content_hash : 判定した時のタイトル＋本文の SHA-256
 	checked_model : 判定に使ったモデル
 	reason : 判定理由（管理者確認用）
 	checked_at : 判定日時
 */

CREATE TABLE IF NOT EXISTS question_injection_check (
    question_id   INTEGER      PRIMARY KEY REFERENCES questions(id) ON DELETE CASCADE,
    status        VARCHAR(20)  NOT NULL
                  CHECK (status IN ('UNCHECKED', 'CLEAN', 'SUSPICIOUS')),
    content_hash  VARCHAR(64)  NOT NULL,  
    checked_model VARCHAR(100),           
    reason        VARCHAR(255),           
    checked_at    TIMESTAMP    NOT NULL DEFAULT now() 
);

-- 管理画面で SUSPICIOUS の一覧を取得するためのインデックス
CREATE INDEX IF NOT EXISTS idx_question_injection_check_status
    ON question_injection_check (status);