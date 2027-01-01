-- 検索インデックス (V4) の変更。インデックスは IMAP から作り直せるので、中身は消し、次の検索で同期し直す
TRUNCATE mail_index, mail_index_folders, mail_index_syncs;

-- IMAP の INTERNALDATE。なければ Date ヘッダー。どちらもなければ NULL (一覧と同じく日時を表示しない)
ALTER TABLE mail_index ALTER COLUMN received_at DROP NOT NULL;

-- 検索はメールボックスの中で新しい順に探す (日時のないメールは最後)
DROP INDEX mail_index_mailbox_id_received_at_idx;
CREATE INDEX mail_index_mailbox_id_received_at_idx ON mail_index (mailbox_id, received_at DESC NULLS LAST, uid DESC);

-- この UIDVALIDITY で、フォルダーの全メールを一度でも同期し終えたか。作り直すと false に戻る
ALTER TABLE mail_index_folders ADD COLUMN is_complete BOOLEAN NOT NULL DEFAULT false;

-- mail_index_syncs.synced_at は、開けなかったフォルダーがあっても、どれも以前に同期し終えたものなら記録する
-- (初めてのフォルダーを同期できなければ記録しない)
