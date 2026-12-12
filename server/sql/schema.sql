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

-- ---------------------------------------------------------------- 0.2.0
-- jazyk účtu a souhlasy se sdílením
ALTER TABLE users ADD COLUMN IF NOT EXISTS lang CHAR(2) NULL;
ALTER TABLE users ADD COLUMN IF NOT EXISTS share_stats TINYINT(1) NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS web_sync TINYINT(1) NOT NULL DEFAULT 0;

-- akvária, která uživatel v appce sám nasdílel (přehled na webu / anonymní komunitní statistiky)
CREATE TABLE IF NOT EXISTS user_aquariums (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id       INT UNSIGNED NOT NULL,
    local_id      INT UNSIGNED NOT NULL,
    name          VARCHAR(60)  NOT NULL,
    volume_l      SMALLINT UNSIGNED NOT NULL,
    water_type    ENUM('TROPICAL','COLD') NOT NULL DEFAULT 'TROPICAL',
    target_temp   DECIMAL(4,1) NULL,
    level         ENUM('OK','WARN','BAD') NULL,
    streak_days   SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    last_fed_at   DATETIME     NULL,
    feeds_30d     SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at    DATETIME     NOT NULL,
    UNIQUE KEY uq_user_local (user_id, local_id),
    CONSTRAINT fk_ua_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_stock (
    aquarium_id   INT UNSIGNED NOT NULL,
    species_id    VARCHAR(64)  NOT NULL,
    count         SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (aquarium_id, species_id),
    KEY idx_species (species_id),
    CONSTRAINT fk_us_aq FOREIGN KEY (aquarium_id) REFERENCES user_aquariums(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- zkušenost se soužitím dvou druhů (species_a < species_b): 1 v pohodě, 0 občas potíže, -1 špatná
CREATE TABLE IF NOT EXISTS pair_ratings (
    user_id       INT UNSIGNED NOT NULL,
    species_a     VARCHAR(64)  NOT NULL,
    species_b     VARCHAR(64)  NOT NULL,
    rating        TINYINT      NOT NULL,
    updated_at    DATETIME     NOT NULL,
    PRIMARY KEY (user_id, species_a, species_b),
    KEY idx_pair (species_a, species_b),
    CONSTRAINT fk_pr_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- jak se druh u lidí chová (klidný / občas agresivní / agresivní)
CREATE TABLE IF NOT EXISTS species_temper_votes (
    user_id       INT UNSIGNED NOT NULL,
    species_id    VARCHAR(64)  NOT NULL,
    temper        ENUM('calm','semi','aggressive') NOT NULL,
    updated_at    DATETIME     NOT NULL,
    PRIMARY KEY (user_id, species_id),
    KEY idx_species (species_id),
    CONSTRAINT fk_tv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- přihlášení na web přes appku: kód z webu potvrzený v appce, nebo jednorázový odkaz z appky
CREATE TABLE IF NOT EXISTS web_login_codes (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    code_hash     CHAR(64)     NOT NULL UNIQUE,
    kind          ENUM('code','link') NOT NULL,
    browser_hash  CHAR(64)     NULL,
    browser_info  VARCHAR(120) NULL,
    country       CHAR(2)      NULL,
    user_id       INT UNSIGNED NULL,
    created_at    DATETIME     NOT NULL,
    expires_at    DATETIME     NOT NULL,
    used_at       DATETIME     NULL,
    KEY idx_expires (expires_at),
    CONSTRAINT fk_wlc_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS web_sessions (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    token_hash    CHAR(64)     NOT NULL UNIQUE,
    user_id       INT UNSIGNED NOT NULL,
    browser_info  VARCHAR(120) NULL,
    created_at    DATETIME     NOT NULL,
    last_seen_at  DATETIME     NOT NULL,
    expires_at    DATETIME     NOT NULL,
    KEY idx_user (user_id),
    CONSTRAINT fk_ws_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------- 0.3.0
-- volitelný e-mail + heslo k účtu, ověřený e-mail = smí psát do komunity, admin = běžný účet s is_admin
ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(190) NULL;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_pending VARCHAR(190) NULL;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified_at DATETIME NULL;
ALTER TABLE users ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255) NULL;
ALTER TABLE users ADD COLUMN IF NOT EXISTS is_admin TINYINT(1) NOT NULL DEFAULT 0;
-- e-mail jen ověřený (čekající je v email_pending), přezdívka unikátní bez ohledu na velikost písmen a diakritiku (collation)
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email ON users (email);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_public_name ON users (public_name);

-- přihlášení appky (víc zařízení jednoho účtu), původní users.token_hash platí dál
CREATE TABLE IF NOT EXISTS user_tokens (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id       INT UNSIGNED NOT NULL,
    token_hash    CHAR(64)     NOT NULL UNIQUE,
    label         VARCHAR(100) NULL,
    created_at    DATETIME     NOT NULL,
    last_used_at  DATETIME     NULL,
    KEY idx_ut_user (user_id),
    CONSTRAINT fk_ut_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- jednorázové odkazy z e-mailů (ověření adresy 24 h, obnova hesla 1 h), v DB jen otisk
CREATE TABLE IF NOT EXISTS email_tokens (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id       INT UNSIGNED NOT NULL,
    kind          ENUM('verify','reset') NOT NULL,
    email         VARCHAR(190) NOT NULL,
    token_hash    CHAR(64)     NOT NULL UNIQUE,
    created_at    DATETIME     NOT NULL,
    expires_at    DATETIME     NOT NULL,
    used_at       DATETIME     NULL,
    KEY idx_et_user (user_id, kind),
    KEY idx_et_expires (expires_at),
    CONSTRAINT fk_et_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- admin už se nepřihlašuje zvlášť: řádek admins je napojený na účet (kvůli admin_id u komentářů a zpráv)
ALTER TABLE admins ADD COLUMN IF NOT EXISTS user_id INT UNSIGNED NULL UNIQUE;
ALTER TABLE admins MODIFY password_hash VARCHAR(255) NULL;
DROP TABLE IF EXISTS admin_tokens;

-- jazyk nápadu (cs / en), výpisy jazyky nemíchají
ALTER TABLE ideas ADD COLUMN IF NOT EXISTS lang CHAR(2) NOT NULL DEFAULT 'cs';
CREATE INDEX IF NOT EXISTS idx_ideas_lang ON ideas (lang, is_hidden);

-- typ vody akvária: přibyla mořská voda (idempotentní)
ALTER TABLE user_aquariums MODIFY water_type ENUM('TROPICAL','COLD','MARINE') NOT NULL DEFAULT 'TROPICAL';
