package org.pi500kbd.app;

interface IUserService {
    // Returns "exit=<code>\n<combined output>"
    String exec(String command) = 1;

    int getUid() = 2;

    void destroy() = 16777114;
}
