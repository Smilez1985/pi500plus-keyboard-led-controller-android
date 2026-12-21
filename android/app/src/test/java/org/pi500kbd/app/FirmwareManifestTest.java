package org.pi500kbd.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

public class FirmwareManifestTest {

    private static FirmwareManifest assetManifest() throws Exception {
        File f = new File("src/main/assets/firmware/manifest.json");
        String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        return FirmwareManifest.parse(json);
    }

    @Test
    public void assetManifestHas120WithAllLayouts() throws Exception {
        FirmwareManifest m = assetManifest();
        assertEquals("1.20", m.latest);
        FirmwareManifest.Release r = m.releases.get("1.20");
        assertNotNull(r);
        for (String layout : new String[]{"ISO", "ANSI", "JIS"}) {
            assertNotNull(layout, r.files.get(layout));
            assertTrue(r.files.get(layout).size > 100000);
            assertEquals(64, r.files.get(layout).sha256.length());
        }
        assertEquals("ab2dc1fd43094d19c2ee379055cc77833b61f7747e4e86b9da25b24bd3537a56",
                r.files.get("ISO").sha256);
    }

    @Test
    public void compareVersions() {
        assertTrue(FirmwareManifest.compareVersions("1.20", "1.11") > 0);
        assertTrue(FirmwareManifest.compareVersions("1.11", "1.20") < 0);
        assertEquals(0, FirmwareManifest.compareVersions("1.20", "1.20"));
        assertTrue(FirmwareManifest.compareVersions("1.100", "1.99") > 0);
    }

    @Test
    public void evaluate() throws Exception {
        FirmwareManifest m = assetManifest();
        assertEquals(FirmwareManifest.State.UPDATE_AVAILABLE, m.evaluate("1.11", true));
        assertEquals(FirmwareManifest.State.UP_TO_DATE, m.evaluate("1.20", true));
        assertEquals(FirmwareManifest.State.NO_CONNECTION, m.evaluate("1.11", false));
    }

    @Test
    public void planDirect() throws Exception {
        FirmwareManifest m = assetManifest();
        List<FirmwareManifest.Step> steps = m.plan("1.11", "ISO");
        assertNotNull(steps);
        assertEquals(1, steps.size());
        assertEquals("1.20", steps.get(0).version);
        assertEquals(0, m.plan("1.20", "ISO").size());
    }

    @Test
    public void planWithRequiredIntermediate() throws Exception {
        String json = "{\"schema\":1,\"latest\":\"1.26\",\"releases\":["
                + "{\"version\":\"1.21\",\"requires\":[],\"files\":{\"ISO\":{\"url\":\"u21\",\"size\":1,\"sha256\":\"s\"}}},"
                + "{\"version\":\"1.26\",\"requires\":[\"1.21\"],\"files\":{\"ISO\":{\"url\":\"u26\",\"size\":1,\"sha256\":\"s\"}}}]}";
        FirmwareManifest m = FirmwareManifest.parse(json);
        List<FirmwareManifest.Step> steps = m.plan("1.19", "ISO");
        assertNotNull(steps);
        assertEquals(2, steps.size());
        assertEquals("1.21", steps.get(0).version);
        assertEquals("1.26", steps.get(1).version);
        // already on 1.21: only 1.26 left
        steps = m.plan("1.21", "ISO");
        assertEquals(1, steps.size());
        assertEquals("1.26", steps.get(0).version);
    }

    @Test
    public void planChainedAndMissing() throws Exception {
        String chained = "{\"schema\":1,\"latest\":\"1.26\",\"releases\":["
                + "{\"version\":\"1.20\",\"requires\":[],\"files\":{\"ISO\":{\"url\":\"u20\",\"size\":1,\"sha256\":\"s\"}}},"
                + "{\"version\":\"1.21\",\"requires\":[\"1.20\"],\"files\":{\"ISO\":{\"url\":\"u21\",\"size\":1,\"sha256\":\"s\"}}},"
                + "{\"version\":\"1.26\",\"requires\":[\"1.21\"],\"files\":{\"ISO\":{\"url\":\"u26\",\"size\":1,\"sha256\":\"s\"}}}]}";
        FirmwareManifest m = FirmwareManifest.parse(chained);
        List<FirmwareManifest.Step> steps = m.plan("1.19", "ISO");
        assertNotNull(steps);
        assertEquals(3, steps.size());
        assertEquals("1.20", steps.get(0).version);
        assertEquals("1.26", steps.get(2).version);
        // missing required release -> null
        String broken = "{\"schema\":1,\"latest\":\"1.26\",\"releases\":["
                + "{\"version\":\"1.26\",\"requires\":[\"1.21\"],\"files\":{\"ISO\":{\"url\":\"u26\",\"size\":1,\"sha256\":\"s\"}}}]}";
        assertNull(FirmwareManifest.parse(broken).plan("1.19", "ISO"));
        // unknown layout -> null
        assertNull(m.plan("1.19", "ANSI"));
    }

    @Test
    public void recommendedDefaultsToLatestAndCanPinOlder() throws Exception {
        String plain = "{\"latest\":\"1.20\",\"releases\":[{\"version\":\"1.20\",\"requires\":[],\"files\":{}}]}";
        FirmwareManifest m1 = FirmwareManifest.parse(plain);
        org.junit.Assert.assertEquals("1.20", m1.recommended);

        String pinned = "{\"latest\":\"1.21\",\"recommended\":\"1.20\",\"releases\":["
                + "{\"version\":\"1.21\",\"requires\":[],\"files\":{}},"
                + "{\"version\":\"1.20\",\"requires\":[],\"files\":{}}]}";
        FirmwareManifest m2 = FirmwareManifest.parse(pinned);
        org.junit.Assert.assertEquals("1.21", m2.latest);
        org.junit.Assert.assertEquals("1.20", m2.recommended);
        // 1.20 installed, 1.21 has a known issue -> no update offered
        org.junit.Assert.assertEquals(FirmwareManifest.State.UP_TO_DATE, m2.evaluate("1.20", true));
        org.junit.Assert.assertEquals(FirmwareManifest.State.UP_TO_DATE, m1.evaluate("1.20", true));
        org.junit.Assert.assertEquals(FirmwareManifest.State.UPDATE_AVAILABLE, m2.evaluate("1.11", true));
    }
}
