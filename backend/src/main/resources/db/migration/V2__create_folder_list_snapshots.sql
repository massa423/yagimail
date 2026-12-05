-- メールボックスごとに、最後に IMAP から取得したフォルダー一覧
-- フォルダー一覧を開いたときに IMAP を待たずに表示するためのもので、件数は取得した時点の値
CREATE TABLE folder_list_snapshots (
    mailbox_id  UUID        PRIMARY KEY REFERENCES mailboxes (id) ON DELETE CASCADE,
    -- Folder の配列
    folders     JSONB       NOT NULL,
    synced_at   TIMESTAMPTZ NOT NULL
);
