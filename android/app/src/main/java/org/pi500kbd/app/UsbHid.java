package org.pi500kbd.app;

import android.content.Context;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.SystemClock;

/**
 * 8.8: raw-HID (Vial) access through Android's UsbManager -- no root/Shizuku needed.
 *
 * Only the Vial interface (32-byte interrupt IN + 32-byte interrupt OUT) is claimed;
 * the boot-keyboard interface (typing) stays with the kernel's usbhid driver. The claim
 * uses force=true, which detaches usbhid only from the claimed interface.
 */
public final class UsbHid {

    public static final String ACTION_PERMISSION = "org.pi500kbd.USB_PERMISSION";
    private static final int VENDOR = 0x2E8A;
    private static final int[] PRODUCTS = {0x0011, 0x0010};   // Pi 500+ / Pi 500 keyboard

    private static Context appCtx;
    private static UsbDeviceConnection conn;
    private static UsbInterface claimed;
    private static UsbEndpoint epIn, epOut;
    private static String status = "nicht initialisiert";

    private UsbHid() {
    }

    public static synchronized void init(Context ctx) {
        if (ctx != null) {
            appCtx = ctx.getApplicationContext();
        }
    }

    public static synchronized String status() {
        return status;
    }

    private static UsbManager manager() {
        if (appCtx == null) {
            return null;
        }
        return (UsbManager) appCtx.getSystemService(Context.USB_SERVICE);
    }

    /** The Pi 500 keyboard (vendor 2e8a, product 0011/0010) from UsbManager, or null. */
    public static synchronized UsbDevice findDevice() {
        UsbManager m = manager();
        if (m == null) {
            return null;
        }
        try {
            for (UsbDevice d : m.getDeviceList().values()) {
                if (d.getVendorId() != VENDOR) {
                    continue;
                }
                for (int p : PRODUCTS) {
                    if (d.getProductId() == p) {
                        return d;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static synchronized boolean hasPermission() {
        UsbManager m = manager();
        UsbDevice d = findDevice();
        return m != null && d != null && m.hasPermission(d);
    }

    /** The Vial raw-HID interface: exactly one 32-byte interrupt IN and one 32-byte interrupt OUT. */
    private static UsbInterface vialInterface(UsbDevice d) {
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface itf = d.getInterface(i);
            UsbEndpoint in = null, out = null;
            for (int e = 0; e < itf.getEndpointCount(); e++) {
                UsbEndpoint ep = itf.getEndpoint(e);
                if (ep.getType() != UsbConstants.USB_ENDPOINT_XFER_INT) {
                    continue;
                }
                if (ep.getDirection() == UsbConstants.USB_DIR_IN && ep.getMaxPacketSize() == 32) {
                    in = ep;
                } else if (ep.getDirection() == UsbConstants.USB_DIR_OUT && ep.getMaxPacketSize() == 32) {
                    out = ep;
                }
            }
            if (in != null && out != null) {
                epIn = in;
                epOut = out;
                return itf;
            }
        }
        return null;
    }

    /** Opens the device and claims only the Vial interface (force = detaches usbhid there only). */
    public static synchronized boolean open() {
        if (conn != null) {
            return true;
        }
        UsbManager m = manager();
        if (m == null) {
            status = "UsbManager nicht verfuegbar";
            return false;
        }
        UsbDevice d = findDevice();
        if (d == null) {
            status = "Tastatur nicht gefunden";
            return false;
        }
        if (!m.hasPermission(d)) {
            status = "USB-Berechtigung fehlt";
            return false;
        }
        UsbInterface itf = vialInterface(d);
        if (itf == null) {
            status = "Vial-Interface nicht gefunden";
            return false;
        }
        UsbInterface vial = itf;
        UsbDeviceConnection c;
        try {
            c = m.openDevice(d);
        } catch (Throwable t) {
            c = null;
        }
        if (c == null) {
            status = "openDevice fehlgeschlagen";
            return false;
        }
        boolean ok;
        try {
            ok = c.claimInterface(vial, true);
        } catch (Throwable t) {
            ok = false;
        }
        if (!ok) {
            try {
                c.close();
            } catch (Throwable ignored) {
            }
            status = "claimInterface fehlgeschlagen";
            return false;
        }
        conn = c;
        claimed = vial;
        status = "offen (Interface " + vial.getId() + ")";
        return true;
    }

    public static synchronized void close() {
        if (conn != null) {
            try {
                if (claimed != null) {
                    conn.releaseInterface(claimed);
                }
                conn.close();
            } catch (Throwable ignored) {
            }
        }
        conn = null;
        claimed = null;
        status = "geschlossen";
    }

    /** One VIA/Vial round trip: 33-byte report in (0x00 + 32), 32-byte reply out; null on failure. */
    public static synchronized byte[] exchange(byte[] report) {
        if (report == null || report.length < 33) {
            return null;
        }
        if (conn == null && !open()) {
            return null;
        }
        byte[] out = new byte[32];
        System.arraycopy(report, 1, out, 0, 32);
        byte[] buf = new byte[32];
        try {
            // drop stale replies (short timeout, at most a few; timeout 0 would block forever)
            for (int i = 0; i < 4; i++) {
                if (conn.bulkTransfer(epIn, buf, 32, 5) < 0) {
                    break;
                }
            }
            int w = conn.bulkTransfer(epOut, out, 32, 200);
            if (w < 0) {
                status = "Schreiben fehlgeschlagen (" + w + ")";
                return null;
            }
            long deadline = SystemClock.elapsedRealtime() + 400;
            while (SystemClock.elapsedRealtime() < deadline) {
                int n = conn.bulkTransfer(epIn, buf, 32, 200);
                if (n == 32) {
                    return buf.clone();
                }
            }
            status = "keine Antwort";
            return null;
        } catch (Throwable t) {
            status = "USB-Fehler: " + t;
            return null;
        }
    }
}
