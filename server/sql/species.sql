-- Akvárko – komunitní knihovna ryb (MariaDB). Spouští se po schema.sql, opakovaně bezpečně.
-- Pozor: migrate.php dělí soubor podle středníku – v komentářích ani řetězcích ho nepoužívej.

-- komunitní druhy od ověřených uživatelů
-- data = JSON ve formátu species.json (bez id) + sources (odkud autor čerpal)
-- status: community = hned veřejný, approved = schválil admin, hidden = skrytý adminem
CREATE TABLE IF NOT EXISTS community_species (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    species_id    VARCHAR(64)  NOT NULL,
    user_id       INT UNSIGNED NULL,
    data          JSON         NOT NULL,
    status        ENUM('community','approved','hidden') NOT NULL DEFAULT 'community',
    admin_note    VARCHAR(500) NULL,
    created_at    DATETIME     NOT NULL,
    updated_at    DATETIME     NOT NULL,
    reviewed_at   DATETIME     NULL,
    approved_at   DATETIME     NULL,
    UNIQUE KEY uq_cs_species (species_id),
    KEY idx_cs_status (status, id),
    KEY idx_cs_user (user_id),
    CONSTRAINT fk_cs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- věrohodnost údajů komunitního druhu: 1 až 5 hvězdiček, jedno hodnocení na uživatele
CREATE TABLE IF NOT EXISTS species_votes (
    species_id    VARCHAR(64)  NOT NULL,
    user_id       INT UNSIGNED NOT NULL,
    rating        TINYINT UNSIGNED NOT NULL,
    updated_at    DATETIME     NOT NULL,
    PRIMARY KEY (species_id, user_id),
    KEY idx_sv_user (user_id),
    CONSTRAINT fk_sv_species FOREIGN KEY (species_id) REFERENCES community_species(species_id) ON DELETE CASCADE,
    CONSTRAINT fk_sv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- poznámky chovatelů k libovolnému druhu (vestavěnému i komunitnímu), lang = cs nebo en
CREATE TABLE IF NOT EXISTS species_notes (
    id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    species_id    VARCHAR(64)  NOT NULL,
    user_id       INT UNSIGNED NOT NULL,
    body          TEXT         NOT NULL,
    lang          CHAR(2)      NOT NULL DEFAULT 'cs',
    is_hidden     TINYINT(1)   NOT NULL DEFAULT 0,
    created_at    DATETIME     NOT NULL,
    KEY idx_sn_species (species_id, id),
    KEY idx_sn_user (user_id),
    CONSTRAINT fk_sn_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- návrhy oprav údajů (fields = JSON pole a navržená hodnota), rozhoduje admin
CREATE TABLE IF NOT EXISTS species_changes (
    id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    species_id    VARCHAR(64)  NOT NULL,
    user_id       INT UNSIGNED NULL,
    fields        JSON         NOT NULL,
    reason        TEXT         NOT NULL,
    sources       TEXT         NULL,
    lang          CHAR(2)      NOT NULL DEFAULT 'cs',
    status        ENUM('open','accepted','rejected') NOT NULL DEFAULT 'open',
    admin_note    VARCHAR(500) NULL,
    reviewed_by   INT UNSIGNED NULL,
    created_at    DATETIME     NOT NULL,
    reviewed_at   DATETIME     NULL,
    KEY idx_sc_species (species_id, status, id),
    KEY idx_sc_status (status, id),
    KEY idx_sc_user (user_id),
    CONSTRAINT fk_sc_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_sc_admin FOREIGN KEY (reviewed_by) REFERENCES admins(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- schválené opravy vestavěných druhů (data = JSON jen se změněnými poli)
CREATE TABLE IF NOT EXISTS species_overrides (
    species_id    VARCHAR(64)  NOT NULL PRIMARY KEY,
    data          JSON         NOT NULL,
    updated_at    DATETIME     NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- čas poslední změny katalogu (i smazání druhu) pro verzi cache v appce
CREATE TABLE IF NOT EXISTS species_meta (
    name          VARCHAR(40)  NOT NULL PRIMARY KEY,
    changed_at    DATETIME     NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
