-- メール検索用に、IMAP から取得したメールのヘッダーを保存する (本文は含まない)
-- 検索は IMAP に接続せずこの表だけで行い、IMAP との差分はバックグラウンドで同期する
CREATE TABLE mail_index (
    mailbox_id  UUID        NOT NULL REFERENCES mailboxes (id) ON DELETE CASCADE,
    -- IMAP の fullName
    folder_id   TEXT        NOT NULL,
    -- IMAP の UID (フォルダーの UIDVALIDITY は mail_index_folders に保存する)
    uid         BIGINT      NOT NULL,
    subject     TEXT        NOT NULL,
    -- 差出人の表示名 (なければアドレス)
    from_name   TEXT        NOT NULL,
    -- IMAP の INTERNALDATE
    received_at TIMESTAMPTZ NOT NULL,
    is_read     BOOLEAN     NOT NULL,
    is_starred  BOOLEAN     NOT NULL,
    -- 件名・差出人・宛先を NFKC 正規化して小文字にしたもの。検索語も同じく正規化して部分一致で探す
    search_text TEXT        NOT NULL,
    PRIMARY KEY (mailbox_id, folder_id, uid)
);

-- 検索はメールボックスの中で新しい順に探す
CREATE INDEX mail_index_mailbox_id_received_at_idx ON mail_index (mailbox_id, received_at DESC, uid DESC);

-- mail_index の各フォルダーの行がどの UIDVALIDITY の UID か。変わったらそのフォルダーの行を作り直す
CREATE TABLE mail_index_folders (
    mailbox_id   UUID   NOT NULL REFERENCES mailboxes (id) ON DELETE CASCADE,
    folder_id    TEXT   NOT NULL,
    uid_validity BIGINT NOT NULL,
    PRIMARY KEY (mailbox_id, folder_id)
);

-- メールボックスの全フォルダーを最後に同期し終えた日時。行がなければまだ一度も同期し終えていない
CREATE TABLE mail_index_syncs (
    mailbox_id UUID        PRIMARY KEY REFERENCES mailboxes (id) ON DELETE CASCADE,
    synced_at  TIMESTAMPTZ NOT NULL
);
