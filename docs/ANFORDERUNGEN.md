# Anforderungsprofil Tatatasta

Stand: nach Requirements-Workshop (Fragen A1–F21 + Nachträge). Alle Angaben beziehen sich auf den Funktionsumfang der Tastatur-App.

## Rahmen

- **Nur persönliche Geräte**: Verteilung per Sideload/APK, kein Play Store, keine Dritt-Nutzer.
- **Referenz**: FUTO Keyboard (AOSP-basiert, privacy-fokussiert, offline-first). Eigener schlanker Ansatz auf `InputMethodService`-Basis.
- **Datenschutz-Grundlinie**: keine Telemetrie, kein Tracking; Cloud-Daten nur E2E-verschlüsselt.

## A. KI-Lernmodell

| Nr | Anforderung | Entscheidung |
|---|---|---|
| A1 | Lerndaten | Tipp-Positionen, Wortliste **und Textkontext** – nur mit E2E-Verschlüsselung, pseudonymer ID und Opt-in |
| A2 | Inferenz | lokal on-device |
| A3 | Modell | neuronales Modell (TensorFlow Lite) |
| A4 | Latenz | < 100 ms |

## B. Geräteübergreifende Synchronisation

| Nr | Anforderung | Entscheidung |
|---|---|---|
| B5 | Auth | anonyme ID + Passphrase (kein E-Mail-Konto; Sync-Schlüssel aus Passphrase abgeleitet) |
| B6 | Sync-Inhalt | Wortliste + Tipp-Offsets + App-Einstellungen |
| B7 | Konflikte | Häufigkeiten serverseitig aufaddieren (Merge) |
| B8 | Kryptografie | Ende-zu-Ende-verschlüsselt; Server sieht nur Chiffrat |

## C. Cloudflare-Hosting

| Nr | Anforderung | Entscheidung |
|---|---|---|
| C9 | Dienste | Worker (Sync-API) + D1 (verschlüsselte Nutzdaten) + R2 (Modell-Backups) |
| C10 | Region | weltweit (durch E2E-Verschlüsselung entschärft) |
| C11 | API-Auth | JWT mit kurzer Laufzeit, pro Gerät |

## D. Datenschutz / DSGVO

| Nr | Anforderung | Entscheidung |
|---|---|---|
| D12 | Pseudonymisierung | pseudonyme Nutzer-ID + Löschfunktion (App + API) |
| D13 | Opt-in | Cloud-KI **default AUS**; lokaler Offline-Modus ist Standard |
| D14 | Transparenz | In-App-Hinweis + README + Privacy Policy |
| D15 | AVV Cloudflare | nicht nötig – Cloudflare verarbeitet nur Chiffrat (Begründung hier dokumentiert) |

## E. App-Verhalten

| Nr | Anforderung | Entscheidung |
|---|---|---|
| E16 | Offline | voll lokal funktionsfähig; Sync pausiert und läuft später nach |
| E17 | Sync-Timing | nur im WLAN, Intervall einstellbar |
| E18 | Telemetrie | keine |

## F. Technik & Scope

| Nr | Anforderung | Entscheidung |
|---|---|---|
| F19 | Plattformen | Android Phones + Tablets |
| F20 | Scope | Cloud-KI als eigenes Folge-Feature/PR (PR #1 bleibt schlank) |
| F21 | Budget | Cloudflare Free Tier |

## G. Nachträge

- **GIFs**: GIF-Panel mit Online-Provider (z. B. Tenor) hinter explizitem Opt-in-Toggle **plus** lokalem GIF-Ordner. INTERNET-Permission nur für den GIF-Modus.
- **Kontextbasierte Wortauswahl**: Vorschläge/Next-Word-Prediction KI-basiert aus dem bisherigen Text im Feld (lokal via TFLite, konsistent mit A2/A4).

## Umsetzungsnotizen

- **Cloud-Sync**: eigener Branch/PR (`cloud/` – Worker + D1 + R2 + wrangler.toml). Abweichung zu B7: Häufigkeits-Merge erfolgt **clientseitig**, da der Server bei E2E-Verschlüsselung (B8) nur Chiffrat sieht.

## Offene Risikohinweise

- **A1 Textkontext** verarbeitet potenziell hochsensible Inhalte (Nachrichten, Passwörter). Zulässig nur in Kombination mit B8 (E2E) + D12 (pseudonym) + D13 (Opt-in). Ohne diese Schutzmaßnahmen wird Textkontext nicht umgesetzt.
