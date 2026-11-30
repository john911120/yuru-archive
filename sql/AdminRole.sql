/*
 管理者権限のための role カラムを site_user に追加します（2026-11 追加・7段階）。
 - 既存ユーザーは全員 USER になります。
 - 管理者は画面からではなく、この SQL の最後の UPDATE 文で DB から直接指定します。
 - ddl-auto=none のため、アプリのデプロイ前にこの SQL を手動で実行してください。
   （実行前にアプリを起動すると、ログイン時に role カラムが無いためエラーになります）
*/

/*
 管理者にするアカウント（ユーザー名を書き換えてから実行してください）
 UPDATE site_user SET role = 'ADMIN' WHERE username = 'ここに管理者のユーザー名';
*/

ALTER TABLE site_user
    ADD COLUMN IF NOT EXISTS role VARCHAR(20) NOT NULL DEFAULT 'USER';
 
ALTER TABLE site_user DROP CONSTRAINT IF EXISTS chk_site_user_role;
ALTER TABLE site_user
    ADD CONSTRAINT chk_site_user_role CHECK (role IN ('USER', 'ADMIN'));