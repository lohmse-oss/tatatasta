# Tatatasta

Eine eigene Android-Tastatur (Soft-Keyboard) auf Basis von `InputMethodService`.

## Features

- Deutsches QWERTZ-Layout inkl. Umlauten (ä, ö, ü) und ß
- Rechtschreib-Vorschläge auf dem Gerät (System-Spellchecker, Deutsch + Englisch) in einer Kandidatenleiste
- Kontextbasierte Wortvorschläge: lernendes Bigram-Modell lokal + optional TFLite-Modell (`app/src/main/assets/models/next_word.tflite`, Vertrag siehe `assets/models/README.md`)
- Kompositavorschläge: Vorschläge für zusammengesetzte Substantive aus gelernten Wortbausteinen inkl. Fugen-s/-es/-en/-n/-er (z. B. „Kühl“ + „Schrank“)
- Auto-Großschreibung nach Leerzeichen/Zeilenumbruch (in den Einstellungen abschaltbar)
- Lernende Wortliste: eigene Wörter werden lokal mitgezählt und bevorzugt vorgeschlagen
- Lernende Tipp-Positionen: die Tastatur merkt sich, wo du Tasten triffst, und korrigiert die Tastenerkennung entsprechend
- GIF-Panel (Taste „GIF“): lokale GIFs aus `files/gifs/` und optional Online-Suche über Tenor (nur mit Opt-in + API-Key in den App-Einstellungen)

## Lokale GIFs

GIFs in den app-eigenen Ordner legen, z. B. per adb:

```bash
adb push mein.gif /sdcard/Android/data/com.lohmse.tatatasta/files/gifs/
```

## Datenschutz

- Keine Analytics, kein Tracking; gelernte Daten liegen im app-privaten Speicher (`SharedPreferences`)
- Die Tastatur-Kernfunktion ist komplett offline
- INTERNET-Berechtigung wird **nur** für die GIF-Online-Suche verwendet und ist in den App-Einstellungen explizit zu aktivieren (Default: aus)

## Projektstruktur

- `app/` – Android-App-Modul (Kotlin, minSdk 24, targetSdk 34)

## Build

Projekt in Android Studio öffnen und „Run" ausführen, oder lokal im Terminal:

```bash
gradle assembleDebug
```

**Ohne PC:** Nach jedem Push baut die GitHub-Action (`.github/workflows/build-apk.yml`) automatisch ein Debug-APK. Download: Repo → **Actions** → laufender Workflow → **Artifacts** → `tatatasta-debug-apk`.

## Installation auf dem Tablet

1. APK aus den Actions-Artefakten laden (Zip entpacken).
2. Auf dem Tablet „Installation aus unbekannten Quellen" für den Browser/Dateimanager erlauben.
3. APK installieren.
4. Android-Einstellungen → System → Sprachen & Eingabe → Virtuelle Tastatur → **Tatatasta** aktivieren und auswählen.

## Tastatur aktivieren

1. App installieren (APK oder direkt aus Android Studio).
2. Android-Einstellungen → System → Sprachen & Eingabe → Virtuelle Tastatur.
3. „Tatatasta" aktivieren und als aktive Tastatur auswählen.
