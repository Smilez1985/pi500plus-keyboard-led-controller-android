# Roadmap

> **Regeln dieser Datei**
> - Was **fehlt** und was „fertig" heißt. Sonst nichts: keine Befunde, keine Lektionen,
>   keine Historie — die stehen in `design.md` oder im Changelog.
> - **Hier** steht auch alles Fertige, das noch **nicht released** ist (auf dem Weg,
>   noch unversioniert, noch nicht veröffentlicht). Das Changelog hat dafür keinen
>   Platz: dort steht nur, was bereits eine Fassung hat.
> - Erledigtes verlässt die Datei; die Fassung, die es ausgeliefert hat, hält es im
>   Changelog fest.
> - Keine Termine als Versprechen — Abhängigkeiten werden als Abhängigkeit benannt.
> - Eine Zeile = ein Vorhaben mit Ziel. Ausführliche Begründungen in `design.md`.

---

## Stand: 2026-12-20 — Gerüst und Dokumente, kein Code

### Offen

- **Firmware-Modul** — Version der Tastatur im Alltag lesen (`bcdDevice`), gegen das
  Manifest vergleichen, Plan mit Zwischenschritt-Kette (`requires`) bilden.
  Fertig: Anzeige „aktuell / verfügbar / nein danke" ohne zu flashen.
- **Firmware-Update ausführen** — BOOTSEL → mounten → UF2 → Gegenlesen, mit Fehlerzustand
  und Rollback-Hinweis. Fertig: 1.11 → 1.20 auf dem Gerät durch die App, Zustand vorher
  und nachher belegt.
- **Menüpunkt „Firmware Update prüfen"** — jederzeit aufrufbar, ändert nichts, zeigt
  Version und Ziel. Fertig: Knopf in der App, kein versteckter Automatismus.
- **Shizuku-Anbindung** — Berechtigung beantragen, Root-Befehle ausführen, Zustand
  sichtbar machen (Shizuku läuft/läuft nicht, Rechte erteilt/verweigert), Rückfall auf
  `su`. Fertig: App meldet den Rechtestand ehrlich und funktioniert mit Shizuku.
- **LED-Steuerung V1** — Anzahl/Geometrie lesen, globale Helligkeit und Hue setzen,
  Farbe/Direct-Modus, Effekt auswählen. Fertig: Änderung ist sofort an der Tastatur
  sichtbar und überlebt bis zum nächsten Einschalten, soweit das Protokoll das hergibt.
- **Firmware-Manifest** — `firmware/manifest.json` mit 1.20 (ISO/ANSI/JIS, sha256) und
  `requires`-Feld, im APK gebündelt und aus dem Repo ladbar. Fertig: App findet ein
  Update ohne eingebaute Versionsnummer.
- **Build** — Gradle-Projekt, GitHub-Action `build-apk` wie im `ci-runner`. Fertig:
  jeder Push auf `main` erzeugt ein APK-Artefakt.

### Später (nicht für V1)

- Eigene LED-Effekte/Animationen (Software-Loop über Direct-Fastset, 9 LEDs/Paket).
- Keymap-Bearbeitung (VIA/Vial) und Unlock.
- USB-Host-API-Weg ohne Root (sobald gemessen ist, dass `claimInterface` mit
  `usbhid` auf diesem Kernel sauber ist).
- Prüfung des Upstream-Repos auf eine neuere Firmware als das Manifest kennt.
