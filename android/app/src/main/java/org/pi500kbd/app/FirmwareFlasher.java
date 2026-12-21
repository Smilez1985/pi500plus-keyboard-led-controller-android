package org.pi500kbd.app;

import java.io.File;

/**
 * 5.5: flashes a verified UF2 into the keyboard's RP2040 via the proven path
 * (pinctrl GPIO 118/121 -> BOOTSEL USB 2e8a:0003 -> vfat mount -> FW.UF2 -> reset).
 * The shell script runs detached (root user service has a short exec timeout); the
 * caller polls {@link #log()} for progress and for ERFOLG / FEHLGESCHLAGEN.
 */
public final class FirmwareFlasher {

    public static final String LOG = "/data/local/tmp/pi500kbd-flash.log";
    private static final String SCRIPT = "/data/local/tmp/pi500kbd-flash.sh";

    private FirmwareFlasher() {
    }

    public static String script(String uf2Path, String targetBcd, String expectedSha) {
        return "#!/system/bin/sh\n"
                + "PIN=/vendor/bin/pinctrl\n"
                + "SRC='" + uf2Path + "'\n"
                + "TARGET_BCD=" + targetBcd + "\n"
                + "EXPECTED_SHA=" + expectedSha + "\n"
                + "MNT=/data/local/tmp/rpi-rp2\n"
                + "log() { echo \"$*\"; }\n"
                + "[ -f \"$SRC\" ] || { log 'FEHLGESCHLAGEN: UF2 fehlt'; exit 10; }\n"
                + "have=$(sha256sum \"$SRC\" | cut -d' ' -f1)\n"
                + "[ \"$have\" = \"$EXPECTED_SHA\" ] || { log \"FEHLGESCHLAGEN: sha256 $have\"; exit 11; }\n"
                + "log 'UF2 ok'\n"
                + "BEFORE=$(ls /sys/block | grep '^sd' | tr '\\n' ' ')\n"
                + "log 'BOOTSEL ausloesen'\n"
                + "$PIN set 121 op pn dl || { log 'FEHLGESCHLAGEN: pinctrl 121'; exit 13; }\n"
                + "$PIN set 118 op pn dh || { log 'FEHLGESCHLAGEN: pinctrl 118'; exit 13; }\n"
                + "$PIN set 121 dh || exit 13\n"
                + "$PIN set 118 dl || exit 13\n"
                + "i=0; BOOT=''\n"
                + "while [ $i -lt 40 ]; do\n"
                + "  for d in /sys/bus/usb/devices/*; do\n"
                + "    [ -f \"$d/idVendor\" ] || continue\n"
                + "    if [ \"$(cat $d/idVendor)\" = 2e8a ] && [ \"$(cat $d/idProduct)\" = 0003 ]; then BOOT=$(basename $d); break; fi\n"
                + "  done\n"
                + "  [ -n \"$BOOT\" ] && break\n"
                + "  sleep 0.5; i=$((i+1))\n"
                + "done\n"
                + "[ -n \"$BOOT\" ] || { log 'FEHLGESCHLAGEN: kein BOOTSEL-Geraet'; $PIN set 121 op pn dl; $PIN set 121 dh; exit 14; }\n"
                + "log \"BOOTSEL $BOOT\"\n"
                + "i=0; NEW=''\n"
                + "while [ $i -lt 40 ]; do\n"
                + "  for b in $(ls /sys/block | grep '^sd'); do\n"
                + "    case \" $BEFORE \" in *\" $b \"*) ;; *) NEW=$b; break ;; esac\n"
                + "  done\n"
                + "  [ -n \"$NEW\" ] && break\n"
                + "  sleep 0.5; i=$((i+1))\n"
                + "done\n"
                + "[ -n \"$NEW\" ] || { log 'FEHLGESCHLAGEN: kein neues Blockgeraet'; exit 15; }\n"
                + "i=0; while [ ! -e \"/dev/block/${NEW}1\" ] && [ $i -lt 20 ]; do sleep 0.5; i=$((i+1)); done\n"
                + "if [ -e \"/dev/block/${NEW}1\" ]; then PART=\"/dev/block/${NEW}1\"; else PART=\"/dev/block/${NEW}\"; fi\n"
                + "log \"Blockgeraet $NEW ($PART)\"\n"
                + "mkdir -p \"$MNT\"\n"
                + "/system/bin/mount -t vfat -o rw \"$PART\" \"$MNT\" || { log 'FEHLGESCHLAGEN: mount'; exit 16; }\n"
                + "log 'kopiere UF2'\n"
                + "cp \"$SRC\" \"$MNT/FW.UF2\" || { log 'FEHLGESCHLAGEN: cp'; /system/bin/umount \"$MNT\"; exit 17; }\n"
                + "sync\n"
                + "/system/bin/umount \"$MNT\" || { log 'FEHLGESCHLAGEN: umount'; exit 18; }\n"
                + "log 'kopiert, warte auf Neustart der Tastatur'\n"
                + "OK=0; NOWBCD=''; i=0\n"
                + "while [ $i -lt 40 ]; do\n"
                + "  for d in /sys/bus/usb/devices/*; do\n"
                + "    [ -f \"$d/idVendor\" ] || continue\n"
                + "    if [ \"$(cat $d/idVendor)\" = 2e8a ] && [ \"$(cat $d/idProduct)\" = 0011 ]; then NOWBCD=$(cat $d/bcdDevice 2>/dev/null); [ \"$NOWBCD\" = \"$TARGET_BCD\" ] && OK=1; fi\n"
                + "  done\n"
                + "  [ $OK -eq 1 ] && break\n"
                + "  sleep 0.5; i=$((i+1))\n"
                + "done\n"
                + "if [ $OK -ne 1 ]; then\n"
                + "  log 'Tastatur-Reset per GPIO 121'\n"
                + "  $PIN set 121 op pn dl; sleep 0.2; $PIN set 121 dh\n"
                + "  i=0\n"
                + "  while [ $i -lt 40 ]; do\n"
                + "    for d in /sys/bus/usb/devices/*; do\n"
                + "      [ -f \"$d/idVendor\" ] || continue\n"
                + "      if [ \"$(cat $d/idVendor)\" = 2e8a ] && [ \"$(cat $d/idProduct)\" = 0011 ]; then NOWBCD=$(cat $d/bcdDevice 2>/dev/null); [ \"$NOWBCD\" = \"$TARGET_BCD\" ] && OK=1; fi\n"
                + "    done\n"
                + "    [ $OK -eq 1 ] && break\n"
                + "    sleep 0.5; i=$((i+1))\n"
                + "  done\n"
                + "fi\n"
                + "log \"hidraw: $(ls /sys/class/hidraw | tr '\\n' ' ')\"\n"
                + "[ $OK -eq 1 ] && { log \"ERFOLG: Firmware $TARGET_BCD aktiv\"; exit 0; }\n"
                + "log \"FEHLGESCHLAGEN: Tastatur nicht auf $TARGET_BCD (bcd=$NOWBCD)\"; exit 19\n";
    }

    /** Only plain values that cannot break out of the generated script. */
    static boolean safeParams(String path, String bcd, String sha) {
        return path != null && path.indexOf('\'') < 0 && path.indexOf('\n') < 0
                && bcd != null && bcd.matches("[0-9]{4}")
                && sha != null && sha.matches("[0-9a-fA-F]{64}");
    }

    /** Starts the detached flash; returns false when the script could not be started. */
    public static boolean start(File uf2, String targetBcd, String expectedSha) {
        if (!safeParams(uf2.getAbsolutePath(), targetBcd, expectedSha)) {
            return false;
        }
        String scriptText = script(uf2.getAbsolutePath(), targetBcd, expectedSha);
        String b64 = android.util.Base64.encodeToString(
                scriptText.getBytes(java.nio.charset.StandardCharsets.UTF_8), android.util.Base64.NO_WRAP);
        String cmd = "echo " + b64 + " | base64 -d > " + SCRIPT + " && chmod 700 " + SCRIPT
                + " && nohup sh " + SCRIPT + " > " + LOG + " 2>&1 < /dev/null & echo started";
        ShizukuShell.Result r = ShizukuShell.exec(cmd);
        return r.exitCode == 0 && r.combined().contains("started");
    }

    public static String log() {
        ShizukuShell.Result r = ShizukuShell.exec("cat " + LOG + " 2>/dev/null");
        return r.combined();
    }

    public static String verify(String uf2Path, String expectedSha) {
        return ShizukuShell.exec("sha256sum '" + uf2Path + "' 2>&1").combined();
    }
}
