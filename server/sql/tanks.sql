-- Akvárko – sdílená (rodinná) akvária. Spouští se po species.sql, opakovaně bezpečně.

CREATE TABLE IF NOT EXISTS shared_tanks (
    id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    owner_id    INT UNSIGNED NOT NULL,
    name        VARCHAR(80)  NOT NULL,
    data        MEDIUMTEXT   NOT NULL,
    version     INT UNSIGNED NOT NULL DEFAULT 1,
    updated_by  INT UNSIGNED NULL,
    created_at  DATETIME     NOT NULL,
    updated_at  DATETIME     NOT NULL,
    KEY idx_st_owner (owner_id),
    CONSTRAINT fk_st_owner FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS shared_tank_members (
    tank_id    INT UNSIGNED NOT NULL,
    user_id    INT UNSIGNED NOT NULL,
    role       ENUM('owner','member') NOT NULL DEFAULT 'member',
    joined_at  DATETIME     NOT NULL,
    PRIMARY KEY (tank_id, user_id),
    KEY idx_stm_user (user_id),
    CONSTRAINT fk_stm_tank FOREIGN KEY (tank_id) REFERENCES shared_tanks(id) ON DELETE CASCADE,
    CONSTRAINT fk_stm_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS shared_tank_invites (
    id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tank_id     INT UNSIGNED NOT NULL,
    code_hash   CHAR(64)     NOT NULL UNIQUE,
    created_by  INT UNSIGNED NULL,
    created_at  DATETIME     NOT NULL,
    expires_at  DATETIME     NOT NULL,
    used_by     INT UNSIGNED NULL,
    used_at     DATETIME     NULL,
    KEY idx_sti_tank (tank_id),
    CONSTRAINT fk_sti_tank FOREIGN KEY (tank_id) REFERENCES shared_tanks(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS shared_tank_events (
    id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tank_id     INT UNSIGNED NOT NULL,
    user_id     INT UNSIGNED NULL,
    kind        ENUM('fed','skipped') NOT NULL,
    at          DATETIME     NOT NULL,
    client_id   VARCHAR(64)  NOT NULL,
    created_at  DATETIME     NOT NULL,
    UNIQUE KEY uq_ste_client (tank_id, client_id),
    KEY idx_ste_tank (tank_id, id),
    CONSTRAINT fk_ste_tank FOREIGN KEY (tank_id) REFERENCES shared_tanks(id) ON DELETE CASCADE,
    CONSTRAINT fk_ste_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
