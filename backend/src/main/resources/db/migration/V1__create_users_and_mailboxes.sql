CREATE TABLE users (
    id          UUID        PRIMARY KEY,
    google_sub  TEXT        NOT NULL UNIQUE,
    email       TEXT        NOT NULL,
    name        TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 1 ユーザーが複数のメールボックスを持てる (マルチメールボックス)
CREATE TABLE mailboxes (
    id                       UUID        PRIMARY KEY,
    user_id                  UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    display_name             TEXT        NOT NULL,
    email_address            TEXT        NOT NULL,

    imap_host                TEXT        NOT NULL,
    imap_port                INTEGER     NOT NULL CHECK (imap_port BETWEEN 1 AND 65535),
    imap_security            TEXT        NOT NULL CHECK (imap_security IN ('SSL_TLS', 'STARTTLS')),
    imap_username            TEXT        NOT NULL,
    -- AES-256-GCM で暗号化した値 ("v1:" + Base64(IV || 暗号文))
    imap_password_encrypted  TEXT        NOT NULL,

    smtp_host                TEXT        NOT NULL,
    smtp_port                INTEGER     NOT NULL CHECK (smtp_port BETWEEN 1 AND 65535),
    smtp_security            TEXT        NOT NULL CHECK (smtp_security IN ('SSL_TLS', 'STARTTLS')),
    smtp_username            TEXT        NOT NULL,
    smtp_password_encrypted  TEXT        NOT NULL,

    trash_folder             TEXT        NOT NULL,
    sent_folder              TEXT        NOT NULL,
    sort_order               INTEGER     NOT NULL DEFAULT 0,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX mailboxes_user_id_sort_order_idx ON mailboxes (user_id, sort_order);
