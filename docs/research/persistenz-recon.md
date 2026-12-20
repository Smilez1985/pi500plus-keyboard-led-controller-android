# Recon: Was bleibt, wenn die App zu ist? (Persistenz der Beleuchtung)

> Sprache: Deutsch | [English](persistenz-recon.en.md)

Stand: 20.12.2026. Nur gelesen (keine Änderungen am Gerät): Firmware-Quellen
`raspberrypi/vial-qmk` (`quantum/rpi.c`, `quantum/rpi.h`, `quantum/vialrgb.c`,
`keyboards/rpi/pi500plus/pi500plus.c`), README von `raspberrypi/keyboard-firmware`
und die eigenen Research-Dokumente.

## Kurzfassung

| Was | Läuft ohne App? | Überlebt App-Schließen | Überlebt Neustart |
|---|---|---|---|
| Firmware-Effekt (Slot 7 gespeichert) | **ja** (RP2040 rechnet selbst) | **ja** | **ja** |
| Direct-Farben / eigenes Preset (0xFC/0x0D) | **ja** (Direct-Modus) | **ja** | **ja** |
| Effekt über eigenes Preset (Software-Animation) | **nein** — rechnet die App | nur solange App läuft | nein |

## Belege (Firmware-Quellen)

- **Modi-Slots**: `RPI_RGB_SEQUENCE_MODES_MAX = 7` (Slots 0–6, Fn+F4-Zyklus; 0 = OFF),
  `RPI_RGB_SEQUENCE_MODE_CUSTOM_INDEX = 7` („Custom“, Standardbelegung: DIRECT),
  `RPI_RGB_MODES_MAX = 8` (Slots 0–7). `quantum/rpi.h`.
- **SET_MODE (0xFC/0x06) schreibt ins NVM/Flash**: Handler → `configure_rpi_rgb_mode()`
  → `nvm_rpi_set_rgb_mode()`. Der Inhalt eines Slots (Effekt, Tempo, fixed_hue, Hue,
  Sat, Startup-Animation, Flags) ist damit **dauerhaft**. `quantum/rpi.c`.
- **Aktiver Slot**: `SET_CURRENT_MODE_INDEX` (0xFC/0x04) mit `save_index=1` →
  `nvm_rpi_set_rgb_mode_index()` → Startmodus nach dem Einschalten.
- **Direct-LEDs**: `SAVE_DIRECT_LEDS` (0xFC/0x0D) → `save_rpi_direct_leds()` →
  `nvm_rpi_set_custom_led()` für alle 85 LEDs (HSV); Platz für
  `RPI_RGB_CUSTOM_LEDS_MAX = 16*6 = 96`. Beim Wechsel in einen DIRECT-Slot lädt
  `set_rpi_rgb_mode()` die gespeicherten LEDs (`load_rpi_direct_leds()`).
- **Boot**: `pi500plus.c` → `rpi_rgb_matrix_startup()` →
  `reload_rpi_rgb_mode_from_eeprom()` + `rgb_matrix_reload_from_eeprom()`, danach die
  Startup-Animation aus `mode.startup_animation` (z. B. `START_ANIM_B_FADE_VAL`).
- **README keyboard-firmware**: „The current illumination mode and colour are stored in
  Flash, outside firmware area … retained when you upgrade … `-w` clears these
  settings.“
- **Effekte lesen keine Per-Tasten-Farben**: `vialrgb_direct_anim.h` ist der einzige
  Effekt, der `g_direct_mode_colors` nutzt; alle anderen nehmen
  `rgb_matrix_config.hsv` (siehe `qmk-effects-recon.md`). Ein Per-Tasten-Modul wie das
  Community-`key_colors` (z. B. `kolbenhans/qmk-vial-keycolors-omarchy` für QMK/Vial)
  gibt es im `raspberrypi/vial-qmk`-Fork **nicht** (Code-Suche `key_colors` bei
  `org:raspberrypi`: 0 Treffer).

## Was die App heute tut (0.13.0)

- **Licht → „Übernehmen“**: `0xFC/0x0D` (Direct-LEDs), dann `0xFC/0x04 [7,1]` (Slot 7
  gespeichert) → bleibt nach App-Schließen und Neustart.
- **Muster → „Behalten“** (Firmware-Effekt): `applyEffect` schreibt Slot 7 (`0xFC/0x06`
  → NVM) und setzt den Index mit `save=1` → läuft im Controller, auch ohne App, auch
  nach Neustart. `LastState` wendet ihn beim App-Start erneut an, falls nötig.
- **Muster → „Behalten“** (eigenes Preset + Effekt): nur `mix_effect`/`mix_preset` in
  den App-Prefs; die Animation rechnet die App (60 ms Frames, Direct-Fastset). Ist die
  App zu, bleibt der zuletzt gesendete Frame im Direct-Puffer stehen (kein Weiterdrehen).

## Optionen für „läuft weiter, wenn die App zu ist“ (Best Practice)

1. **Firmware-Effekt wählen** (Standard-Modus) — die einzige Variante, die der
   LED-Controller ohne Host wirklich selbst animiert; überlebt Schließen und Neustart.
   Schon gebaut.
2. **Statisches eigenes Muster** — „Übernehmen“ speichert Direct-LEDs + Index; nach dem
   Start zeigt die Tastatur das Muster. Schon gebaut.
3. **Effekt über eigenes Preset (Software-Mix)** — technisch nicht auf dem RP2040
   möglich, solange die Firmware Effekte nicht per-Tasten färbt. Drei Wege:
   - **A. Vordergrund-Dienst + `BOOT_COMPLETED`**: die App hält die Frame-Schleife in
     einem Foreground-Service (mit Benachrichtigung) am Leben, auch wenn die Activity
     geschlossen ist; nach Neustart startet ein `BOOT_COMPLETED`-Empfänger den Dienst
     wieder. Grenzen: Android kann Services unter Speicherdruck beenden, Force-Stop
     verhindert den Neustart; Akkuverbrauch; kein Ersatz für Firmware.
   - **B. Snapshot in die Tastatur**: beim Beenden/„Behalten“ des Mixes den letzten
     Frame per `0xFC/0x0D` als Direct-LEDs speichern und Index 7 setzen → nach dem
     Neustart steht das Standbild in den Preset-Farben (keine Bewegung, aber Farbe da).
   - **C. Firmware-Wunsch**: ein `key_colors`-ähnliches Modul (Per-Tasten-Basis für
     Effekte) bei `raspberrypi/vial-qmk` anregen/PR — außerhalb unserer Reichweite.

## Empfehlung

- **Zuerst A** (etappe klein halten: erst Dienst + Benachrichtigung + `BOOT_COMPLETED`)
  und in der UI ehrlich sagen: „läuft, solange der Dienst läuft“.
- **B als Zusatz** beim „Behalten“ eines Mixes (Schalter „beim Beenden als Standbild in
  die Tastatur schreiben“), damit nach einem Neustart garantiert die richtigen Farben
  leuchten.
- **C** als Issue-Text vorbereiten (nicht Voraussetzung).
