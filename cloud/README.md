# Tatatasta Cloud-Sync (Cloudflare Worker)

Sync-API gemäß `docs/ANFORDERUNGEN.md` (Block B/C/D). Nur für persönliche Geräte, E2E-verschlüsselt.

## Endpunkte

| Methode | Pfad | Auth | Beschreibung |
|---|---|---|---|
| POST | `/api/register` | nein | `{user_id (UUID), salt, verifier}` → legt pseudonymen Account an (D12) |
| POST | `/api/login` | nein | `{user_id, verifier}` → JWT (HS256, 15 min, C11) |
| POST | `/api/sync/push` | Bearer JWT | `{device_id, blobs: [{key, data, updated_at}]}` – `data` ist base64-Chiffrat (B8) |
| GET | `/api/sync/pull?since=…&device_id=…` | Bearer JWT | alle Blobs des Users (optional inkrementell) |
| DELETE | `/api/account` | Bearer JWT | löscht alle Nutzdaten des Users (D12) |
| GET | `/api/health` | nein | Healthcheck |

## Sicherheitsmodell

- **B5**: Passphrase verlässt das Gerät nie. Client berechnet `verifier = SHA-256(salt + user_id + passphrase)`; der Server speichert nur salt + verifier.
- **B8**: `sync_blobs.data` enthält ausschließlich clientseitig verschlüsselte Daten (Schlüssel aus der Passphrase, z. B. PBKDF2 → AES-GCM). Der Server kann nichts lesen.
- **B7-Abweichung**: Häufigkeits-Merge passiert **clientseitig** (Pull → lokal entschlüsseln → mergen → Push), da der Server nur Chiffrat sieht.
- **C11**: JWT mit `JWT_SECRET` (via `wrangler secret put`), Laufzeit 15 Minuten.

## Deploy

Voraussetzung: Node.js + Wrangler auf einem PC (z. B. Termux auf dem Tablet). **API-Token nie committen oder teilen** – lokal als Env-Variable oder per `wrangler login` (OAuth).

```bash
npm install -g wrangler
wrangler login                                  # oder: export CLOUDFLARE_API_TOKEN=…
wrangler d1 create tatatasta                    # database_id notieren
# database_id in wrangler.toml eintragen
wrangler d1 execute tatatasta --file=schema.sql # Schema einspielen
wrangler secret put JWT_SECRET                  # langes zufälliges Secret
wrangler deploy                                 # Worker veröffentlichen
```

Danach die Worker-URL in der App eintragen (App-Einstellungen → Sync-URL).

## Lokal testen

```bash
wrangler dev --local
curl http://localhost:8787/api/health
```
