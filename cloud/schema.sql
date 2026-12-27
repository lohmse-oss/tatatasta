-- Tatatasta Sync-DB (Cloudflare D1)
-- Alle Nutzdaten in sync_blobs.data sind E2E-verschlüsselt (base64); der Server sieht nur Chiffrat.

CREATE TABLE IF NOT EXISTS users (
    user_id   TEXT PRIMARY KEY,          -- pseudonyme UUID (D12), kein Klarname
    salt      TEXT NOT NULL,             -- Salt für den Passphrase-Verifier (B5)
    verifier  TEXT NOT NULL,             -- SHA-256(salt + user_id + passphrase); Passphrase selbst kommt nie an
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS sync_blobs (
    user_id    TEXT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    device_id  TEXT NOT NULL,            -- Geräte-ID des Clients
    key        TEXT NOT NULL,            -- z. B. "words", "tap_offsets", "settings"
    data       TEXT NOT NULL,            -- base64-Chiffrat (B8)
    updated_at TEXT NOT NULL,            -- ISO-8601, für inkrementelles Pull
    PRIMARY KEY (user_id, device_id, key)
);

CREATE INDEX IF NOT EXISTS idx_sync_blobs_updated ON sync_blobs (user_id, updated_at);
