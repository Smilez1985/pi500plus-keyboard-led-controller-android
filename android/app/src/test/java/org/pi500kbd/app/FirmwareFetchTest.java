package org.pi500kbd.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

public class FirmwareFetchTest {
    @Test
    public void sha256OfKnownInput() throws Exception {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                FirmwareFetch.sha256Hex("abc".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void urlAllowListRejectsShellMeta() {
        org.junit.Assert.assertTrue(FirmwareFetch.isSafeUrl(
                "https://raw.githubusercontent.com/r/k/main/k/pi500plus-keyboard-fw-iso.uf2"));
        org.junit.Assert.assertTrue(FirmwareFetch.isSafeUrl(
                "https://cdn.jsdelivr.net/gh/raspberrypi/keyboard-firmware@main/keyboard/x.uf2"));
        org.junit.Assert.assertFalse(FirmwareFetch.isSafeUrl(
                "https://example.com/x.uf2'; rm -rf / #"));
        org.junit.Assert.assertFalse(FirmwareFetch.isSafeUrl("https://example.com/a b.uf2"));
        org.junit.Assert.assertFalse(FirmwareFetch.isSafeUrl("file:///etc/passwd"));
        org.junit.Assert.assertFalse(FirmwareFetch.isSafeUrl(null));
    }

    @Test
    public void flashParamsRejectMeta() {
        String sha = "ab2dc1fd43094d19c2ee379055cc77833b61f7747e4e86b9da25b24bd3537a56";
        org.junit.Assert.assertTrue(FirmwareFlasher.safeParams(
                "/data/data/x/cache/firmware/ISO-" + sha + ".uf2", "0120", sha));
        org.junit.Assert.assertFalse(FirmwareFlasher.safeParams(
                "/tmp/x'; rm -rf / #", "0120", sha));
        org.junit.Assert.assertFalse(FirmwareFlasher.safeParams("/tmp/x.uf2", "01;0", sha));
        org.junit.Assert.assertFalse(FirmwareFlasher.safeParams("/tmp/x.uf2", "0120", "zz"));
    }

    @Test
    public void sha256OfEmpty() throws Exception {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                FirmwareFetch.sha256Hex(new byte[0]));
    }
}
