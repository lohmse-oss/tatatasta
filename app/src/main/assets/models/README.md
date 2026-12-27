# TFLite-Modell: next_word.tflite

Die kontextbasierte Wortvorhersage lädt optional `next_word.tflite` aus diesem
Ordner (`app/src/main/assets/models/next_word.tflite`).

## Modell-Vertrag

- **Input**: `float32[1][16]` – Hash-Werte (mod 1000, skaliert auf 0..1) der letzten
  bis zu 16 Kontextwörter (älteste zuerst, Rest 0).
- **Output**: `float32[1][N]` – Boost-Scores für die übergebenen Kandidaten
  (in der Reihenfolge, in der sie übergeben werden, max. N = Kandidatenanzahl).

Die App sortiert die Kandidaten anhand der Scores neu. Ist das Modell nicht
vorhanden oder schlägt die Inferenz fehl, greift automatisch der lokale
Bigram-Fallback (`NGramPredictor` / `WordStore`).

## Training/Export

Training extern (z. B. mit TensorFlow/Python auf den lokal gesammelten Bigram-Daten),
Export als TFLite-Flatbuffer und hier als `next_word.tflite` ablegen.
