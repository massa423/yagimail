-- メールボックスのフォルダーごとに、最後に IMAP から取得したメール一覧の先頭ページ (offset=0)
-- メール一覧を開いたときに IMAP を待たずに表示するためのもので、既読・スターは取得した時点の値
CREATE TABLE mail_list_snapshots (
    mailbox_id  UUID        NOT NULL REFERENCES mailboxes (id) ON DELETE CASCADE,
    -- IMAP の fullName
    folder_id   TEXT        NOT NULL,
    -- MailItem の配列 (新しい順)
    mails       JSONB       NOT NULL,
    synced_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (mailbox_id, folder_id)
);
