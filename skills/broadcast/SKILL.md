---
name: broadcast
description: "Färbt die F1–F12-Reihe der Pi 500+-Tastatur über die LED-Controller-App per Android-Broadcast (org.pi500kbd.action.STATUS_SET / STATUS_CLEAR) und nimmt sie wieder zurück. MUSS genutzt werden, wenn eine Statusmeldung (CI grün/rot, Agentenzustand, sonst etwas, das am Gerät kurz sichtbar sein soll) auf der Tastatur erscheinen oder verschwinden soll — ohne die App zu öffnen."
metadata: {"emoji": "🚦", "requires": {"bins": ["android-shizuku-cli"]}}
---

# Status-Zeile F1–F12 per Broadcast

Die App **Pi 500+ Keyboard LED Controller** (`org.pi500kbd.app`, ab 0.32.11)
lässt sich von außen sagen, die Funktionstastenreihe F1–F12 farbig zu malen.
Ein Broadcast setzt die Reihe, ein zweiter nimmt sie zurück. Es gibt keine
App-Oberfläche dafür — der Absender (du) bestimmt Farbe und Zeitpunkt.

**Voraussetzungen:**

- App installiert, Info-Tab: Schalter **„Status-Zeile F1–F12 per Broadcast
  erlauben“** ist an (Standard: an).
- Der Vordergrunddienst läuft (App seit dem Boot einmal geöffnet). Sonst
  nimmt der explizite Aufruf `-n org.pi500kbd.app/.StatusReceiver` den
  Broadcast trotzdem an.
- Das Tastaturlicht ist an (ist es aus, kommt `fehler: Licht ist aus`).

## Senden

In der Minis-Sandbox über Shizuku:

```sh
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#22CC22'"
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_SET --es colors '#22CC22,#CC2222,,,,,,,,,,'"
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_CLEAR"
```

Auf dem Gerät in jeder Shell (Termux, `adb shell`): dieselben Zeilen ohne
das `android-shizuku-cli exec "…"`-Mantel, also `am broadcast …`.

| Extra | Bedeutung |
|---|---|
| `color` | Eine Farbe für die ganze Reihe: `#RRGGBB` (auch `#RGB` oder ohne `#`). |
| `colors` | Komma-Liste bis 12 Farben, je eine für F1…F12. Leere Stelle, `-` oder `_` lässt die Taste, wie sie ist. `color` und `colors` lassen sich mischen (`colors` gewinnt je Stelle). |

`STATUS_CLEAR` braucht keine Extras und nimmt, was gesetzt wurde: die vorher
gemerkten LED-Farben, einen vorher laufenden Firmware-Effekt oder
Software-Mix.

## Antwort lesen

`am broadcast` druckt sie hinter `Broadcast completed:`; `result=0` heißt
erledigt, `result=1` Fehler mit Grund in `data`.

| data | wann |
|---|---|
| `gesetzt` | Reihe gefärbt |
| `zurueck` | zurückgenommen (auch wenn nichts gesetzt war) |
| `fehler: Farbe nicht #RRGGBB: <wert>` | Farbe unlesbar |
| `fehler: keine Farbe (color=#RRGGBB oder colors=#RRGGBB,...)` | kein Extra mitgegeben |
| `fehler: Status-Zeile ist aus (Info-Tab)` | Schalter in der App aus |
| `fehler: Licht ist aus` | Tastaturlicht war aus — wird nicht eingeschaltet |
| `fehler: Tastatur nicht erreichbar` / `… nicht lesbar` | keine USB-/Shizuku-Berechtigung oder keine Tastatur |

## Was die Zeile beendet

- Ein `STATUS_SET` bei schon aktiver Zeile ändert nur die Farben; der
  gemerkte Zustand davor bleibt.
- Jede Farbaktion in der App (Licht-Editor „Übernehmen“, Effekt-Vorschau im
  Muster-Tab) beendet die Zeile — die Oberfläche übernimmt. Die Zeile ist
  für einen Moment gedacht, kein dauerhaftes Preset.
- Schalter im Info-Tab aus: neue `STATUS_SET` werden abgelehnt, eine aktive
  Zeile wird dabei zurückgenommen.

## Muster

CI-Ergebnis anzeigen, solange ein Lauf läuft bzw. bis der User es sieht:

```sh
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#22CC22'"   # grün = ok
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#CC2222'"   # rot = Fehler
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_CLEAR"                      # zurück
```

Mehrere Zustände in einer Reihe (F1 CI, F2 Agent, Rest unangetastet):

```sh
android-shizuku-cli exec "am broadcast -a org.pi500kbd.action.STATUS_SET --es colors '#22CC22,#CC2222'"
```

## Grenzen

- Der Empfänger ist exportiert und verlangt keine Berechtigung — jede App
  und die Shell dürfen die Reihe setzen. Der Schalter im Info-Tab ist die
  Absichtserklärung, keine Zugangssperre.
- Nur die F-Tasten-Reihe (F1–F12, VIA-Keycodes `0x3A`–`0x45`). Andere Tasten
  bleiben unberührt.
- Kein Blinken, kein Text — nur Farben je Taste.
