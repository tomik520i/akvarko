-- Akvárko – schéma databáze (MariaDB)
-- Spouští se opakovaně bezpečně (IF NOT EXISTS).

CREATE TABLE IF NOT EXISTS users (
    id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    public_name     VARCHAR(40)  NOT NULL,
    token_hash      CHAR(64)     NULL UNIQUE,
    source          ENUM('app','web') NOT NULL DEFAULT 'app',
    contact_name    VARCHAR(80)  NULL,
    contact_email   VARCHAR(190) NULL,
    device_model    VARCHAR(100) NULL,
    android_version VARCHAR(20)  NULL,
    app_version     VARCHAR(20)  NULL,
    is_banned       TINYINT(1)   NOT NULL DEFAULT 0,
    created_ip      VARCHAR(45)  NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at    DATETIME     NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS admins (
    id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    username        VARCHAR(40)  NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at   DATETIME     NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- přihlášení admina v mobilní appce (dlouhodobý token)
CREATE TABLE IF NOT EXISTS admin_tokens (
    id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    admin_id        INT UNSIGNED NOT NULL,
    token_hash      CHAR(64)     NOT NULL UNIQUE,
    label           VARCHAR(100) NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at    DATETIME     NULL,
    CONSTRAINT fk_admin_tokens_admin FOREIGN KEY (admin_id) REFERENCES admins(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- konverzace uživatel <-> admin (jedno vlákno na uživatele)
CREATE TABLE IF NOT EXISTS messages (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id         INT UNSIGNED NOT NULL,
    sender          ENUM('user','admin') NOT NULL,
    admin_id        INT UNSIGNED NULL,
    kind            ENUM('napad','chyba','dotaz','jine') NULL,
    body            TEXT         NOT NULL,
    app_version     VARCHAR(20)  NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at         DATETIME     NULL,
    INDEX idx_messages_user (user_id, id),
    INDEX idx_messages_unread (sender, read_at),
    CONSTRAINT fk_messages_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- jednoduchý rate-limit (registrace, zprávy, přihlášení)
CREATE TABLE IF NOT EXISTS rate_events (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    bucket          VARCHAR(40)  NOT NULL,
    subject         VARCHAR(80)  NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_rate (bucket, subject, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- komunitní fórum „Nápady na vylepšení“
CREATE TABLE IF NOT EXISTS ideas (
    id               INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id          INT UNSIGNED NOT NULL,
    title            VARCHAR(120) NOT NULL,
    body             TEXT         NOT NULL,
    status           ENUM('new','planned','progress','done','declined') NOT NULL DEFAULT 'new',
    admin_note       VARCHAR(500) NULL,
    votes            INT UNSIGNED NOT NULL DEFAULT 0,
    comments         INT UNSIGNED NOT NULL DEFAULT 0,
    is_hidden        TINYINT(1)   NOT NULL DEFAULT 0,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_activity_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ideas_top (is_hidden, votes),
    INDEX idx_ideas_activity (is_hidden, last_activity_at),
    INDEX idx_ideas_user (user_id),
    CONSTRAINT fk_ideas_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- jeden lajk na uživatele a nápad
CREATE TABLE IF NOT EXISTS idea_votes (
    idea_id          INT UNSIGNED NOT NULL,
    user_id          INT UNSIGNED NOT NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idea_id, user_id),
    INDEX idx_votes_user (user_id),
    CONSTRAINT fk_votes_idea FOREIGN KEY (idea_id) REFERENCES ideas(id) ON DELETE CASCADE,
    CONSTRAINT fk_votes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- komentáře; user_id NULL = admin, is_system = automatická zpráva o změně stavu
CREATE TABLE IF NOT EXISTS idea_comments (
    id               BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    idea_id          INT UNSIGNED NOT NULL,
    user_id          INT UNSIGNED NULL,
    admin_id         INT UNSIGNED NULL,
    body             TEXT         NOT NULL,
    is_system        TINYINT(1)   NOT NULL DEFAULT 0,
    is_hidden        TINYINT(1)   NOT NULL DEFAULT 0,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_comments_idea (idea_id, id),
    CONSTRAINT fk_comments_idea FOREIGN KEY (idea_id) REFERENCES ideas(id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_admin FOREIGN KEY (admin_id) REFERENCES admins(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
