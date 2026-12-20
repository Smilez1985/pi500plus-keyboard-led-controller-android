package org.pi500kbd.app;

interface IUserService {
    // Returns "exit=<code>\n<combined output>"
    String exec(String command) = 1;

    int getUid() = 2;

    // Opens a /dev/hidraw* node; returns the fd or a negative value on error.
    int hidOpen(String path) = 3;

    // Writes one report (33 bytes: report id 0x00 + 32) and reads one 32-byte report.
    byte[] hidExchange(in byte[] report) = 4;

    void hidClose() = 5;

    void destroy() = 16777114;
}
