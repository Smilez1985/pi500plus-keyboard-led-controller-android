# Android gegen Linux — was von der Linux-Vorlage direkt übernehmbar ist und was wir selbst bauen

> Sprache: Deutsch | [English](android-vs-linux.en.md)

Stand: 20.12.2026. Gemessen auf dem Raspberry Pi 500+ mit LineageOS (Android 17,
Kernel 6.18.62-g6a08ef0fe6e1-v8-16k, aarch64). Quellen soweit nicht anders benannt:
Code von `raspberrypi/rpi-keyboard-config` und `raspberrypi/keyboard-firmware`,
Android-Dokumentation und Messungen per Shizuku/Root auf dem Gerät.

> **Regeln dieser Datei**
> - Recherche und Bestandsaufnahme, kein Vertrag. Was gilt, steht in
>   `../blaupause/design.md`.
> - „Gemessen“ heißt: auf dem Gerät mit Befehl nachgesehen. „Quelle: Web/Doku“ heißt:
>   gelesen, nicht hier gemessen. „Offen“ heißt: nicht gemessen.
> - Die Gegenüberstellung gilt für den Pi 500+ mit LineageOS-KonstaKANG-Kernel;
>   andere Android-Builds können in Rechten und Modulen abweichen (benannt unten).

---

## 1. Kurzantwort

Android ist im Kern Linux, und **die ganze Kernel-Seite ist unverändert vorhanden und
wird von uns gar nicht angefasst**: `hid`, `hidraw`, `usbhid`, `hid_generic`,
`usb_storage`, `vfat` sind eingebaut (gemessen in `/proc/config.gz`), das Gerät
erscheint genauso als `/dev/hidraw3` mit denselben Report-Deskriptoren wie unter
Raspberry Pi OS, und `/proc/device-tree` und `/sys` sehen identisch aus.

Was fehlt, ist **die Userspace-Umgebung der Linux-Vorlage**: udev, `bash`,
`udevadm`, `lsblk`, Python, `libhidapi-hidraw`, udisks-Automount, systemd. Nichts
davon betrifft das Geräteprotokoll; es betrifft Werkzeuge drumherum. Deshalb:

- **Direkt übernehmen:** Firmware-Images (unverändert), Protokoll und Befehls-Codes,
  GPIO-Nummern und die BOOTSEL-Sequenz, sysfs-Pfade, Effektliste, Keycode-Werte,
  Prüfkriterien (VIA ≥ 9, Vial ≥ 4, Firmware ≥ 1.20).
- **Selbst bauen:** den Protokoll-Client in Java (ersetzt `libhidapi` + Python),
  Root-Zugang über Shizuku UserService (ersetzt udev/Gruppe), Update-Orchestrierung
  mit `/sys`-Polling statt `udevadm`/`lsblk`, Manifest/sha256/`requires`-Kette,
  UI, Muster-Speicher, Restore beim Start.
- **Gar nicht nötig:** Kernel-Treiber, Firmware-Änderung, QMK-Build, Kernel-Module,
  eigene udev-Regeln.

## 2. Gemessene Gegenüberstellung (20.12.2026)

| Baustein | Linux-Vorlage (Raspberry Pi OS) | Android auf dem Pi 500+ | Urteil |
|---|---|---|---|
| Kernel-Treiber für die Tastatur | `usbhid` + `hid-generic` + `hidraw`; keine Pi-Sondertreiber | `CONFIG_HID=y`, `CONFIG_HIDRAW=y`, `CONFIG_USB_HID=y`, `CONFIG_HID_GENERIC=y` (aus `/proc/config.gz`); Module `hid_generic`, `usbhid`, `hid_multitouch` in `/sys/module` | **identisch, übernehmen = nichts tun** |
| hidraw-Knoten | `/dev/hidraw*`, vom Kernel angelegt | `/dev/hidraw0…4` (Major 503), `hidraw3` = Vial-Interface (Report-Deskriptor `06 60 ff 09 61 …`) | **identisch** |
| Gerät finden | hidapi-Enumerate: VID `2e8a`, PID `0011`, Serial `vial:f64c2b3c`, Usage Page `0xFF60`, Usage `0x61` | Dieselben Werte in `/sys/class/hidraw/hidraw*/device/uevent` (`HID_ID`, `HID_UNIQ`, `HID_PHYS`) und im `report_descriptor`; Datei ist `r--r--r--` → **auch für die App ohne Root lesbar** | übernehmen als `/sys`-Suche statt hidapi |
| Zugriffsrecht auf `/dev/hidraw*` | udev-Regel `99-rpi-keyboard.rules`: `0660 GROUP=plugdev TAG+=uaccess` | ueventd-Regel `/system/etc/ueventd.rc:78`: `/dev/hidraw* 0660 system system` (gemessen in der Datei); die Gruppe `system` erreicht keine App | **äquivalenter Mechanismus, aber nicht für Apps nutzbar** → Root/Shizuku (gemessen) oder USB-Host-API (offen) |
| SELinux | nicht aktiv | `getenforce` = **Permissive** (gemessen); `CONFIG_SECURITY_SELINUX=y` | hier keine Hürde; bei enforcing-Builds offen |
| Transport-API | `libhidapi-hidraw.so.0` (C, ctypes-Wrapper) | Keine `libhidapi*` in `/system/lib64` oder `/vendor/lib64` (gemessen) | **selbst bauen**: `open`/`read`/`write` auf den hidraw-FD (Datei-I/O, 33 Byte mit Report-ID `0x00` schreiben, 32 Byte lesen — am Gerät gemessen) |
| Nachrichtenformat | 33-Byte-Report, Antwort 32 Byte, `cmd`/`subcmd`-Abgleich, max. 5 Wiederholungen | unverändert (am Gerät per `hidraw3` verifiziert: VIA 9, Vial 6, 85 LEDs) | **1:1 übernehmen** |
| GPIO / BOOTSEL | `pinctrl set 121 op pn dl; set 118 op pn dh; set 121 dh; set 118 dl` (`KEYB_RUN`, `KEYB_BOOTSEL`) | `/vendor/bin/pinctrl` vorhanden und kennt beide: `118: … // KEYB_BOOTSEL/GPIO18`, `121: … // KEYB_RUN/GPIO21` (gemessen) | **1:1 übernehmen** |
| RP2040-BOOTSEL-Laufwerk | udev/udisks mounten `RPI-RP2` automatisch, Skript nutzt `lsblk` + `udevadm info` | kein Automount, kein `lsblk`, kein `udevadm`; aber `usb_storage`-Modul ist da, Gerät erscheint als `/dev/block/sdb1` (gemessen beim Flash 1.11→1.20), `vfat` im Kernel (`CONFIG_VFAT_FS=y`), `/system/bin/mount` + `umount` + `sync` funktionieren | **Methode neu (Java + `/sys/block`-Polling), Ablauf gleich** |
| Firmware-Dateien | `/usr/lib/firmware/raspberrypi/keyboard/*.uf2` + `versions.txt` (Debian-Paket) | Kein `/usr/lib/firmware` vorgesehen → UF2+Manifest ins APK-Asset bzw. von GitHub (sha256-gesichert) | **selbst bauen** (Manifest/Download) |
| Update-Skript | `bash`, `getopts`, `lsusb -v`, `udevadm`, `lsblk` | kein `bash`, kein `lsusb`, kein `udevadm`, kein `lsblk` (gemessen: `command -v` findet nichts davon, nur `sh`/toybox) | **in Java nachbauen; Ablauf als Vorlage** |
| Protokoll-Werkzeug | Python `rpi-keyboard-config` (BSD-3) + `RPiKeyboardConfig`-Paket | kein `python`/`python3` (gemessen) | **Port nach Java**; Daten (Effekte, Keycodes) übernehmen |
| Geräte-/Board-Erkennung | `/proc/device-tree/model`, `chosen/rpi-boardrev-ext`, `chosen/rpi-country-code`; USB-Produktstring | `/proc/device-tree/model` = „Raspberry Pi 500 Rev 1.0“, `rpi-boardrev-ext` lesbar (gemessen) | **identisch** |
| Aufräumen der Linux-Rechte | udev-Regel + `plugdev` | entfällt; Root eröffnet `/dev/hidraw*` (am Gerät per Shizuku-tauglichem Weg gemessen: `chmod`/Open als Root) | — |
| Einstellungen nach Login wiederherstellen | systemd-User-Service (`wobbo/rpi500plus-led`) | kein systemd → `BOOT_COMPLETED`-Receiver + Start-Hook in der App | **selbst bauen** (Android-Weg) |
| USB-Host-Sicht der App | n/a | Feature `android.hardware.usb.host` vorhanden (gemessen `pm list features`); `/dev/bus/usb/*` ist `root:usb 0660`, Zugriff nur über `UsbManager`; `claimInterface(force=true)` detachtt den Kernel-Treiber (Quelle: Android-Doku/Web) | **offen**: ob der Detach am Vial-Interface (1.1) klappt, ohne die Tastatur (Interface 0) zu stören, ist **nicht gemessen** |

## 3. Was direkt übernommen wird (Detail)

1. **Firmware-Images** — `pi500plus-keyboard-fw-iso.uf2` (und ANSI/JIS) unverändert,
   SHA-256 aus dem Upstream-Repo (`ab2dc1fd…` für ISO 1.20), Prüfsumme im Manifest.
   Keine Neukompilierung, kein QMK/Vial-Build nötig.
2. **Geräteidentität** — VID `0x2e8a`, PID `0x0011` (500+; `0x0010` = 500),
   Usage Page `0xFF60`, Usage `0x61`, Serial `vial:f64c2b3c`, Bootloader `2e8a:0003`.
3. **Protokoll** — VIA `0x01–0x08`, Vial `0xFE` (Sub `0x00` Info, `0x05–0x08` Unlock),
   VialRGB `0x40–0x44` (Direct-Fastset `<H start><B count>` + 3×HSV, max. 9 LEDs/Paket),
   RPi `0xFC 0x01–0x0E` (Version, Presets, Hue, Brightness, Direct-LEDs speichern).
4. **Prüfkriterien** — VIA-Protokoll ≥ 9, Vial-Protokoll ≥ 4, Firmware-Version ≥ 1.20;
   VialRGB-Flag Bit 0; LED-Geometrie über `0x44` (x, y, Flags, Row, Col).
5. **GPIO** — Nummern `118` (BOOTSEL) und `121` (RUN), Reihenfolge der vier `pinctrl`-Aufrufe,
   Fallback-Reset `121 dl; 121 dh`, Wartezeiten (BOOTSEL-Gerät ≤ 20 s).
6. **Daten** — 45 Effektnamen/IDs, VIA-Keycode-Tabelle (702 Zeilen `keycodes.py` als
   Wertetabelle), Switch-Matrix ISO/ANSI/JIS und die Pi-500→500+-Konvertierung,
   Preset-Aufbau (Flags, Speed, Fixed-Hue, Start-Animation `0x00–0x04`, Hue, Sat).
7. **Fehlersemantik des Originals** — keine gefundene Tastatur = benannter Abbruch,
   „unable to open device“ statt stillem Weiterlaufen, sha256-Prüfung vor jedem Flash.

## 4. Was wir selbst bauen müssen (Detail)

| Teil | Warum es die Vorlage nicht hergibt | Android-Weg (entschieden) |
|---|---|---|
| hidraw-I/O in Java | kein `libhidapi`, kein Python | `FileInputStream`/`FileOutputStream` auf den FD (Root über Shizuku UserService), 33-Byte-Write / 32-Byte-Read wie am Gerät gemessen |
| Root-Brücke | Android-Apps haben kein `plugdev`; udev-Regel greift nicht | Shizuku-Berechtigung + **UserService** (läuft als root); `su` als Rückfall (Etappe 1 gebaut) |
| Persistenter HID-Kanal | Linux startet je Aufruf einen Prozess — dort egal, unter Android bindet Shizuku pro Aufruf | derselbe UserService hält später den hidraw-FD offen (geplant Etappe 2.5) |
| Gerätesuche | hidapi `hid_enumerate` fehlt | `/sys/class/hidraw/*/device/report_descriptor` + `uevent` nach `0660ff0961`/`2e8a`/`0011` durchsuchen (ohne Root lesbar) |
| Geräteversion/Variante | `lsusb -v` fehlt | `/sys/bus/usb/devices/<n>/bcdDevice`, `product`, `/proc/device-tree/chosen/rpi-boardrev-ext` |
| Update-Ablauf | `udevadm`, `lsblk`, `bash` fehlen | `/sys/bus/usb/devices` und `/sys/block` in Schleife abfragen; `mount -t vfat`; `cp`; `sync`; `umount`; Erfolg nur bei `bcdDevice` = Ziel und `0xFF60` vorhanden |
| Manifest, Download, Kette | kein Debian-Paket, kein `versions.txt`-Zugriff garantiert | `firmware/manifest.json` (Version, URL, Größe, sha256, `requires`), im APK gebündelt, aus dem Repo aktualisierbar |
| Oberfläche, Muster, Speicher | GTK4/GNOME-Integration nicht übertragbar | eigene Android-UI (`KeyboardView`), `PatternStore` (JSON), Restore beim Start |
| Benachrichtigung/Zustand | systemd-Service | `BOOT_COMPLETED`-Receiver, App-Start |
| Ohne Root | Linux braucht `plugdev`-Gruppe (kein Root!) | **offen**: USB-Host-API + `claimInterface(force=true)` — erst messen, dann entscheiden |

## 5. Was nicht nötig ist

- Kein Kernel-Treiber, kein Kernel-Patch, keine Module: `hidraw` ist eingebaut.
- Keine Änderung an der Tastatur-Firmware (die RP2040-Firmware bleibt Raspberry PIs
  offizielle Vial-QMK-Fassung).
- Kein eigener QMK-Build, kein `libhidapi`-Port, keine Python-Laufzeit, kein udev/init.
- Keine udev-Regel-Änderung: die Systemregel (`0660 system system`) existiert; Apps
  kommen ohnehin nicht in Gruppe `system`, deshalb der Root-Weg.

## 6. Offen (nicht gemessen)

- USB-Host-API-Weg ohne Root: ob `claimInterface(force=true)` am Vial-Interface 1.1
  den Kernel-Treiber löst und die Tastatur am Boot-Interface 0 weiter tippt.
- SELinux **enforcing** (ein anderer LineageOS-Build): ob der UserService-Kontext
  `hidraw` öffnen und `pinctrl` schreiben darf; hier ist SELinux permissive.
- Ob andere Kernel-Builds `hidraw`/`vfat`/`usb_storage` alle eingebaut haben
  (hier: ja; `CONFIG_HIDRAW=y` usw. aus `/proc/config.gz` gelesen).
- Ob `ueventd.rc` auf anderen Android-Ständen dieselbe `hidraw`-Regel enthält.
