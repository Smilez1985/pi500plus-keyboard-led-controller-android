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

    // Input event device (root, read-only, no EVIOCGRAB): 0 ok, <0 error.
    int inputOpen(String path) = 6;

    // Returns one input_event encoded as (type << 32) | (code << 16) | (value & 0xFFFF);
    // -1 timeout, -2 error/closed.
    long inputRead(String path, int timeoutMs) = 7;

    void inputClose(String path) = 8;

    void destroy() = 16777114;
}
