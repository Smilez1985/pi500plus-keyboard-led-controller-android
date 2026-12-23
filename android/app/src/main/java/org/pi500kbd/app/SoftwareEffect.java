package org.pi500kbd.app;

import java.util.List;
import java.util.Random;

/**
 * Faithful software re-implementation of the VialRGB / QMK RGB-matrix effects for the
 * keyboard preview and for "effect over my own preset colours".
 *
 * Formulas follow vial-qmk quantum/rgb_matrix/animations/*.h and the runners in
 * quantum/rgb_matrix/animations/runners/*.h (speed = 255, config.hsv = base colour).
 * Stateful effects (rain, fractal, digital rain, heatmap, reactive) keep their buffer
 * across frames, exactly like the firmware does.
 *
 * The base colour per LED is either the user's preset HSV (own preset mode) or a
 * uniform HSV from the global hue (firmware default preview).
 */
public final class SoftwareEffect {

    private SoftwareEffect() {
    }

    public static final class Engine {
        /** QMK rgb_matrix speed default (0..255); firmware preview and software frames share one value. */
        public static final int SPEED = 128;

        /** 8.5: the tempo in use (0..255), set from the slider in the Patterns tab. */
        private final int speed;

        private final List<Keyboard.Led> leds;
        private final int[] base;      // HSV per LED (0..255)
        private final int n;
        private final int[] cur;       // current HSV per LED (0..255)
        private final Random rnd = new Random();

        // reactive: last hit per LED (time in ms, -1 = none)
        private final long[] hitAt;
        private static final int MAX_HITS = 8;
        private final int[] hitLed = new int[MAX_HITS];
        private final long[] hitMs = new long[MAX_HITS];
        private int hitCount;

        // stateful timers
        private long rainNext = 0;
        private long fractalNext = 0;
        private int fractalMid;
        private boolean[][] fractalGrid;
        private int[][] matrixLed;     // [row][col] -> led index or -1
        private int[][] matrix;        // digital rain buffer [row][col] 0..255
        private int drop = 0;
        private int decay = 0;
        private long dropNext = 0;
        private long heatNext = 0;
        private final int[] heat;
        private final long[] raindropOff;
        private int lastEffect = -1;
        private boolean inited = false;

        public Engine(List<Keyboard.Led> leds, int[] baseHsv) {
            this(leds, baseHsv, SPEED);
        }

        public Engine(List<Keyboard.Led> leds, int[] baseHsv, int speed) {
            this.speed = Math.max(0, Math.min(255, speed));
            this.leds = leds;
            this.n = leds.size();
            this.base = new int[n * 3];
            for (int i = 0; i < n * 3; i++) {
                base[i] = (baseHsv != null && i < baseHsv.length) ? baseHsv[i] : 0;
            }
            cur = new int[n * 3];
            System.arraycopy(base, 0, cur, 0, n * 3);
            hitAt = new long[n];
            for (int i = 0; i < n; i++) {
                hitAt[i] = -1;
            }
            heat = new int[n];
            raindropOff = new long[n];
            for (int i = 0; i < n; i++) {
                raindropOff[i] = -1;
            }

            int rows = 0;
            int cols = 0;
            for (Keyboard.Led l : leds) {
                rows = Math.max(rows, l.row + 1);
                cols = Math.max(cols, l.col + 1);
            }
            matrixLed = new int[rows][cols];
            matrix = new int[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    matrixLed[r][c] = -1;
                }
            }
            for (int i = 0; i < n; i++) {
                Keyboard.Led l = leds.get(i);
                if (l.row < rows && l.col < cols) {
                    matrixLed[l.row][l.col] = i;
                }
            }
            fractalMid = Math.max(1, cols / 2);
            fractalGrid = new boolean[rows][fractalMid];
        }

        /** Registers a key press on this LED (linux evdev code mapped to LED index). */
        public void hit(int ledIndex, long tMs) {
            if (ledIndex < 0 || ledIndex >= n) {
                return;
            }
            hitAt[ledIndex] = tMs;
            hitLed[hitCount % MAX_HITS] = ledIndex;
            hitMs[hitCount % MAX_HITS] = tMs;
            hitCount++;
            // typing heatmap: QMK process_rgb_matrix_typing_heatmap
            int row = leds.get(ledIndex).row;
            int col = leds.get(ledIndex).col;
            int self = idx(matrixLed, row, col);
            if (self >= 0) {
                heat[self] = qadd8(heat[self], 32);
            }
            for (int r = 0; r < matrixLed.length; r++) {
                for (int c = 0; c < matrixLed[r].length; c++) {
                    int j = matrixLed[r][c];
                    if (j < 0) {
                        continue;
                    }
                    if (r == row && c == col) {
                        if (self < 0) {
                            heat[j] = qadd8(heat[j], 32);
                        }
                    } else {
                        int dx = leds.get(j).x - leds.get(ledIndex).x;
                        int dy = leds.get(j).y - leds.get(ledIndex).y;
                        int dist = (int) Math.sqrt(dx * dx + dy * dy);
                        if (dist <= 40) {
                            int amount = qsub8(40, dist);
                            if (amount > 16) {
                                amount = 16;
                            }
                            heat[j] = qadd8(heat[j], amount);
                        }
                    }
                }
            }
        }

        private static int idx(int[][] m, int r, int c) {
            if (r < 0 || r >= m.length || c < 0 || c >= m[r].length) {
                return -1;
            }
            return m[r][c];
        }

        /** Computes the LED state for time tMs (elapsed since the effect started). */
        public int[] render(int effectId, long tMs) {
            if (effectId != lastEffect) {
                lastEffect = effectId;
                initEffect(effectId);
            }
            switch (effectId) {
                case 0: // OFF
                    allOff();
                    break;
                case 1: // DIRECT
                case 2: // SOLID_COLOR
                    copyBase();
                    break;
                case 3: { // ALPHAS_MODS: alphas = colour 1, mods = colour 2 (hue + speed)
                    copyBase();
                    for (int i = 0; i < n; i++) {
                        if ((leds.get(i).flags & 1) != 0) {
                            cur[i * 3] = (base[i * 3] + speed) & 0xFF;
                        }
                    }
                    break;
                }
                case 4: { // GRADIENT_UP_DOWN: h += scale * (y >> 4) (QMK)
                    for (int i = 0; i < n; i++) {
                        int h = base[i * 3] + gradScale() * (leds.get(i).y >> 4);
                        set(i, h, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 5: { // GRADIENT_LEFT_RIGHT
                    for (int i = 0; i < n; i++) {
                        int h = base[i * 3] + ((gradScale() * leds.get(i).x) >> 5);
                        set(i, h, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 6: { // BREATHING
                    int time = timeI(tMs);
                    int wave = Math.abs(sin8(time / 2) - 128) * 2;
                    for (int i = 0; i < n; i++) {
                        set(i, base[i * 3], base[i * 3 + 1], scale8(wave, base[i * 3 + 2]));
                    }
                    break;
                }
                case 7:
                case 8: { // BAND_SAT / BAND_VAL
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        int d = Math.abs(scale8(leds.get(i).x, 228) + 28 - time) * 8;
                        int hue = base[i * 3];
                        int sat = base[i * 3 + 1];
                        int val = base[i * 3 + 2];
                        if (effectId == 7) {
                            int s = sat - d;
                            set(i, hue, scale8(s < 0 ? 0 : s, sat), val);
                        } else {
                            int v = val - d;
                            set(i, hue, sat, scale8(v < 0 ? 0 : v, val));
                        }
                    }
                    break;
                }
                case 9:
                case 10:
                case 11:
                case 12: { // BAND_PINWHEEL_SAT/VAL, BAND_SPIRAL_SAT/VAL
                    int time = timeI(tMs);
                    int cx = 112;
                    int cy = 32;
                    for (int i = 0; i < n; i++) {
                        int dx = leds.get(i).x - cx;
                        int dy = leds.get(i).y - cy;
                        int ang = atan2_8(dy, dx);
                        int dist = (int) Math.sqrt(dx * dx + dy * dy);
                        int hue = base[i * 3];
                        int sat = base[i * 3 + 1];
                        int val = base[i * 3 + 2];
                        if (effectId == 9) {
                            int s = scale8(sat - time - ang * 3, sat);
                            set(i, hue, s, val);
                        } else if (effectId == 10) {
                            int v = scale8(val - time - ang * 3, val);
                            set(i, hue, sat, v);
                        } else if (effectId == 11) {
                            int s = scale8(sat + dist - time - ang, sat);
                            set(i, hue, s, val);
                        } else {
                            int v = scale8(val + dist - time - ang, val);
                            set(i, hue, sat, v);
                        }
                    }
                    break;
                }
                case 13: { // CYCLE_ALL
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        set(i, time, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 14: { // CYCLE_LEFT_RIGHT
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        set(i, leds.get(i).x - time, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 15: { // CYCLE_UP_DOWN
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        set(i, leds.get(i).y - time, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 16: { // RAINBOW_MOVING_CHEVRON
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        int h = base[i * 3] + Math.abs(leds.get(i).y - 32) + (leds.get(i).x - time);
                        set(i, h, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 17:
                case 18: { // CYCLE_OUT_IN / DUAL
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        int dx = leds.get(i).x - 112;
                        int dy = leds.get(i).y - 32;
                        int dist = (int) Math.sqrt(dx * dx + dy * dy);
                        set(i, 3 * dist / 2 + time, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 19:
                case 20: { // CYCLE_PINWHEEL / SPIRAL
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        int dx = leds.get(i).x - 112;
                        int dy = leds.get(i).y - 32;
                        int ang = atan2_8(dy, dx);
                        int dist = (int) Math.sqrt(dx * dx + dy * dy);
                        int h = effectId == 19 ? ang + time : dist - time - ang;
                        set(i, h, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 21:
                case 22:
                case 23: { // DUAL_BEACON, RAINBOW_BEACON, RAINBOW_PINWHEELS
                    int t16 = scale16by8(tMs, speed / 4) & 0xFF;
                    int sinv = sin8(t16) - 128;
                    int cosv = cos8(t16) - 128;
                    for (int i = 0; i < n; i++) {
                        int dx = leds.get(i).x - 112;
                        int dy = leds.get(i).y - 32;
                        int off;
                        if (effectId == 21) {
                            off = (dy * cosv + dx * sinv) / 128;
                        } else if (effectId == 22) {
                            off = (dy * 2 * cosv + dx * 2 * sinv) / 128;
                        } else {
                            off = (dy * 3 * cosv + (56 - Math.abs(dx)) * 3 * sinv) / 128;
                        }
                        set(i, base[i * 3] + off, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 24: // RAINDROPS
                    raindrops(tMs);
                    break;
                case 25: // JELLYBEAN_RAINDROPS
                    jellybean(tMs);
                    break;
                case 26: { // HUE_BREATHING
                    int time = timeI(tMs);
                    int d = scale8(Math.abs(sin8(time / 2) - 128) * 2, 12);
                    for (int i = 0; i < n; i++) {
                        set(i, base[i * 3] + d, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 27: { // HUE_PENDULUM
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        int d = scale8(Math.abs(sin8(time) + leds.get(i).x - 128) * 2, 12);
                        set(i, base[i * 3] + d, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 28: { // HUE_WAVE
                    int time = timeI(tMs);
                    for (int i = 0; i < n; i++) {
                        int d = scale8(Math.abs(leds.get(i).x - time), 24);
                        set(i, base[i * 3] + d, base[i * 3 + 1], base[i * 3 + 2]);
                    }
                    break;
                }
                case 29: // TYPING_HEATMAP
                    typingHeatmap(tMs);
                    break;
                case 30: // DIGITAL_RAIN
                    digitalRain(tMs);
                    break;
                case 31:
                case 32:
                case 33:
                case 34:
                case 35:
                case 36:
                case 37:
                case 38: // SOLID_REACTIVE family
                    solidReactive(effectId, tMs);
                    break;
                case 39:
                case 40:
                case 41:
                case 42: // SPLASH family
                    splash(effectId, tMs);
                    break;
                case 43: // PIXEL_RAIN
                    pixelRain(tMs);
                    break;
                case 44: // PIXEL_FRACTAL
                    pixelFractal(tMs);
                    break;
                default:
                    copyBase();
                    break;
            }
            return cur.clone();
        }

        // ----------------------------------------------------------- helpers ----

        private void initEffect(int effectId) {
            copyBase();
            for (int i = 0; i < n; i++) {
                hitAt[i] = -1;
                heat[i] = 0;
            }
            hitCount = 0;
            rainNext = -1;
            fractalNext = -1;
            dropNext = -1;
            heatNext = -1;
            drop = 0;
            decay = 0;
            for (int r = 0; r < matrix.length; r++) {
                for (int c = 0; c < matrix[r].length; c++) {
                    matrix[r][c] = 0;
                    fractalGrid[r][c < fractalGrid[r].length ? c : 0] = false;
                }
            }
            for (boolean[] row : fractalGrid) {
                java.util.Arrays.fill(row, false);
            }
            boolean darkAtStart = effectId == 29 || effectId == 30 || effectId == 43
                    || (effectId >= 39 && effectId <= 42);
            if (darkAtStart) {
                allOff();
            }
        }

        private void allOff() {
            for (int i = 0; i < n; i++) {
                cur[i * 3] = base[i * 3];
                cur[i * 3 + 1] = base[i * 3 + 1];
                cur[i * 3 + 2] = 0;
            }
        }

        private void copyBase() {
            System.arraycopy(base, 0, cur, 0, n * 3);
        }

        private void set(int i, int h, int s, int v) {
            cur[i * 3] = ((h % 256) + 256) % 256;
            cur[i * 3 + 1] = Math.max(0, Math.min(255, s));
            cur[i * 3 + 2] = Math.max(0, Math.min(255, v));
        }

        private int timeI(long t) {
            // effect_runner_i: time = scale16by8(g_rgb_timer, speed/4 + 1)
            return scale16by8(t, speed / 4 + 1) & 0xFF;
        }

        private int gradScale() {
            // scale8(64, rgb_matrix_config.speed)
            return scale8(64, speed);
        }

        private int speedPlus1() {
            return qadd8(speed, 1);
        }

        /** DIGITAL_RAIN tick: 16 ms at speed 128, faster with a higher tempo (min 4 ms). */
        static int digitalRainTickMs(int speed) {
            return Math.max(4, (16 * 128) / Math.max(4, speed));
        }

        private static int qadd8(int a, int b) {
            int r = a + b;
            return r > 255 ? 255 : r;
        }

        private static int qsub8(int a, int b) {
            int r = a - b;
            return r < 0 ? 0 : r;
        }

        private static int scale8(int i, int scale) {
            return (((i & 0xFF) * (1 + scale)) >> 8) & 0xFF;
        }

        private static int scale16by8(long i, int scale) {
            return (int) ((i * (1 + scale)) >> 8);
        }

        private static int sin8(int x) {
            double v = Math.sin((x & 0xFF) * 2.0 * Math.PI / 256.0);
            return (int) Math.round(128 + 127 * v);
        }

        private static int cos8(int x) {
            return sin8(x + 64);
        }

        private static int atan2_8(int y, int x) {
            double a = Math.atan2(y, x);
            int v = (int) Math.round(a * 256.0 / (2.0 * Math.PI));
            return v & 0xFF;
        }

        // ------------------------------------------------- stateful effects ----

        /**
         * RAINDROPS: every trigger one random LED is hit. Over the firmware default hue QMK
         * nudges its hue; over an own preset the hit LED switches off briefly (visible in
         * the preset colours too) and comes back after ~180 ms.
         */
        private void raindrops(long tMs) {
            if (rainNext < 0) {
                for (int i = 0; i < n; i++) {
                    set(i, base[i * 3], base[i * 3 + 1], base[i * 3 + 2]);
                    raindropOff[i] = -1;
                }
                rainNext = tMs;
            }
            boolean restored = false;
            for (int i = 0; i < n; i++) {
                if (raindropOff[i] >= 0 && tMs >= raindropOff[i]) {
                    raindropOff[i] = -1;
                    set(i, base[i * 3], base[i * 3 + 1], base[i * 3 + 2]);
                    restored = true;
                }
            }
            if (restored) {
                // state already updated above
            }
            if (tMs >= rainNext) {
                rainNext = tMs + 18;          // QMK trigger rate at speed 128 (~18 ms)
                int i = rnd.nextInt(n);
                set(i, base[i * 3], base[i * 3 + 1], 0);
                raindropOff[i] = tMs + 180;
            }
        }

        /** JELLYBEAN_RAINDROPS: every trigger one random LED takes a random colour of the preset. */
        private void jellybean(long tMs) {
            if (rainNext < 0) {
                for (int i = 0; i < n; i++) {
                    int src = rnd.nextInt(n);
                    set(i, base[src * 3], base[src * 3 + 1], base[src * 3 + 2]);
                }
                rainNext = tMs;
            }
            if (tMs >= rainNext) {
                rainNext = tMs + 8;
                int i = rnd.nextInt(n);
                int src = rnd.nextInt(n);
                set(i, base[src * 3], Math.max(127, base[src * 3 + 1]), base[src * 3 + 2]);
            }
        }

        /** TYPING_HEATMAP: brightness from the heat buffer (decays 1 per 25 ms), preset hue. */
        private void typingHeatmap(long tMs) {
            if (heatNext < 0) {
                heatNext = tMs;
            }
            boolean decrease = tMs - heatNext >= 25;
            if (decrease) {
                heatNext = tMs;
            }
            for (int i = 0; i < n; i++) {
                int val = heat[i];
                int v = qadd8(170, val) - 170;
                set(i, base[i * 3], base[i * 3 + 1], scale8(v * 3, base[i * 3 + 2]));
                if (decrease) {
                    heat[i] = qsub8(val, 1);
                }
            }
        }

        /** DIGITAL_RAIN: drops fall column by column; lit pixels use the preset colour. */
        private void digitalRain(long tMs) {
            if (dropNext < 0) {
                dropNext = tMs;
                drop = 0;
                decay = 0;
                for (int r = 0; r < matrix.length; r++) {
                    java.util.Arrays.fill(matrix[r], 0);
                }
            }
            int maxIntensity = 255;
            int pureGreen = 191;
            int decayTicks = 255 / maxIntensity + 1;
            // QMK's DIGITAL_RAIN ignores rgb_matrix_config.speed (the firmware falls
            // as fast as the matrix task runs); the software effect honours the tempo
            // slider: 128 = 16 ms tick (as before), 255 = 8 ms, lower = slower.
            int tickMs = digitalRainTickMs(speed);
            if (tMs - dropNext >= tickMs) {
                dropNext = tMs;
                decay++;
                int rows = matrix.length;
                for (int col = 0; col < matrix[0].length; col++) {
                    for (int row = 0; row < rows; row++) {
                        if (row == 0 && drop == 0 && rnd.nextInt(24) == 0) {
                            matrix[row][col] = maxIntensity;
                        } else if (matrix[row][col] > 0 && matrix[row][col] < maxIntensity) {
                            if (decay >= decayTicks) {
                                matrix[row][col]--;
                            }
                        }
                    }
                }
                if (decay >= decayTicks) {
                    decay = 0;
                }
                if (++drop > 28) {
                    drop = 0;
                    for (int row = rows - 1; row > 0; row--) {
                        for (int col = 0; col < matrix[row].length; col++) {
                            if (row == rows - 1 && matrix[row][col] == maxIntensity) {
                                matrix[row][col]--;
                            }
                            if (matrix[row - 1][col] >= maxIntensity) {
                                matrix[row - 1][col] = maxIntensity - 1;
                                matrix[row][col] = maxIntensity;
                            }
                        }
                    }
                }
            }
            for (int r = 0; r < matrix.length; r++) {
                for (int c = 0; c < matrix[r].length; c++) {
                    int led = matrixLed[r][c];
                    if (led < 0) {
                        continue;
                    }
                    int val = matrix[r][c];
                    int factor = Math.min(255, val * 3);
                    set(led, base[led * 3], base[led * 3 + 1],
                            scale8(factor, base[led * 3 + 2]));
                }
            }
        }

        /**
         * SOLID_REACTIVE family, faithful to vial-qmk:
         * 32 SOLID_REACTIVE — base colour at rest, a hit shifts its hue by up to 64 (effect_runner_reactive);
         * 33/34 WIDE/MULTIWIDE, 35/36 CROSS/MULTICROSS, 37/38 NEXUS/MULTINEXUS are splash-style
         * (effect_runner_reactive_splash): dark at rest, a hit lights the neighbourhood with a
         * variant-specific falloff: wide = dist*5, cross = cross distance, nexus = radius 72 + dy/4 hue.
         */
        private void solidReactive(int effectId, long tMs) {
            final int count = Math.min(hitCount, MAX_HITS);
            if (effectId == 31) {
                // SOLID_REACTIVE_SIMPLE: dark at rest, brightens the hit key and decays
                for (int i = 0; i < n; i++) {
                    long best = -1;
                    int bestDist = 0;
                    for (int k = 0; k < count; k++) {
                        int slot = hitCount - 1 - k;
                        int led = hitLed[slot % MAX_HITS];
                        long dt = tMs - hitMs[slot % MAX_HITS];
                        if (dt > 255) {
                            continue;
                        }
                        int dx = leds.get(i).x - leds.get(led).x;
                        int dy = leds.get(i).y - leds.get(led).y;
                        int dist = (int) Math.sqrt(dx * dx + dy * dy);
                        if (best < 0 || dt < best) {
                            best = dt;
                            bestDist = dist;
                        }
                    }
                    int lv = 0;
                    if (best >= 0) {
                        long off = scale16by8(best, speedPlus1());
                        lv = (int) Math.max(0, 255 - off - bestDist);
                    }
                    set(i, base[i * 3], base[i * 3 + 1],
                            scale8(lv, base[i * 3 + 2]));
                }
                return;
            }
            if (effectId == 32) {
                // SOLID_REACTIVE: effect_runner_reactive. Only the LED's own last hit counts;
                // at rest offset = 255 -> add = 0 -> base colour stays.
                for (int i = 0; i < n; i++) {
                    long dt = -1;
                    for (int k = 0; k < count; k++) {
                        int slot = hitCount - 1 - k;
                        if (hitLed[slot % MAX_HITS] == i) {
                            dt = tMs - hitMs[slot % MAX_HITS];
                            break;
                        }
                    }
                    int offset = 255;
                    if (dt >= 0) {
                        offset = (int) Math.min(255, scale16by8(dt, speedPlus1()));
                    }
                    int add = scale8(255 - offset, 64);
                    set(i, base[i * 3] + add, base[i * 3 + 1], base[i * 3 + 2]);
                }
                return;
            }
            // 33..38: effect_runner_reactive_splash. Multi variants take all tracked hits,
            // the plain ones only the most recent one. Dark at rest.
            final boolean multi = (effectId == 34 || effectId == 36 || effectId == 38);
            final int start = multi ? (hitCount - count) : (hitCount - 1);
            if (count <= 0) {
                for (int i = 0; i < n; i++) {
                    set(i, base[i * 3], base[i * 3 + 1], 0);
                }
                return;
            }
            for (int i = 0; i < n; i++) {
                int h = base[i * 3];
                int sAcc = base[i * 3 + 1];
                int vAcc = 0;
                for (int slotAll = start; slotAll < hitCount; slotAll++) {
                    int slot = ((slotAll % MAX_HITS) + MAX_HITS) % MAX_HITS;
                    int led = hitLed[slot];
                    long dt = tMs - hitMs[slot];
                    if (dt < 0) {
                        dt = 0;
                    }
                    int dx = leds.get(i).x - leds.get(led).x;
                    int dy = leds.get(i).y - leds.get(led).y;
                    int dist = (int) Math.min(255, Math.sqrt(dx * dx + dy * dy));
                    int tick = scale16by8(dt, speedPlus1()) & 0xFFFF;
                    long effect;
                    if (effectId == 33 || effectId == 34) {          // WIDE / MULTIWIDE
                        effect = tick + dist * 5;
                    } else if (effectId == 35 || effectId == 36) {   // CROSS / MULTICROSS
                        int ax = Math.min(255, Math.abs(dx) * 16);
                        int ay = Math.min(255, Math.abs(dy) * 16);
                        effect = tick + dist + Math.min(ax, ay);
                    } else {                                         // NEXUS / MULTINEXUS
                        effect = tick - dist;
                        if (effect < 0) {
                            effect += 65536;       // uint16 underflow -> clamped to 255 below
                        }
                        if (dist > 72) {
                            effect = 255;
                        }
                        if ((dx > 8 || dx < -8) && (dy > 8 || dy < -8)) {
                            effect = 255;
                        }
                        h = base[i * 3] + dy / 4;
                    }
                    if (effect > 255) {
                        effect = 255;
                    }
                    vAcc = qadd8(vAcc, (int) (255 - effect));
                }
                set(i, h, sAcc, scale8(vAcc, base[i * 3 + 2]));
            }
        }

        /** SPLASH family: dark at rest; key hits send a fading wave over the preset colours. */
        private void splash(int effectId, long tMs) {
            for (int i = 0; i < n; i++) {
                int v = 0;
                for (int k = 0; k < Math.min(hitCount, MAX_HITS); k++) {
                    int slot = hitCount - 1 - k;
                    if (slot < 0) {
                        continue;
                    }
                    int led = hitLed[slot % MAX_HITS];
                    long t = hitMs[slot % MAX_HITS];
                    if (effectId == 39 || effectId == 40) {
                        // MULTISPLASH / SPLASH: only the most recent hit
                        if ((effectId == 39) && k > 0) {
                            break;
                        }
                    }
                    int dx = leds.get(i).x - leds.get(led).x;
                    int dy = leds.get(i).y - leds.get(led).y;
                    int dist = (int) Math.sqrt(dx * dx + dy * dy);
                    long tick = scale16by8(tMs - t, speedPlus1());
                    if (tick > 255) {
                        continue;
                    }
                    // uint16_t arithmetic in QMK: tick - dist underflows when dist > tick -> 255 -> no light
                    int effect = (int) (tick - dist);
                    if (effect < 0 || effect > 255) {
                        effect = 255;
                    }
                    int add = 255 - effect;
                    v = qadd8(v, add);
                }
                set(i, base[i * 3], base[i * 3 + 1], scale8(v, base[i * 3 + 2]));
            }
        }

        /** PIXEL_RAIN: every (320 - speed) ms one random LED is switched off or lit in its preset colour. */
        private void pixelRain(long tMs) {
            if (rainNext < 0) {
                rainNext = tMs;
                allOff();
            }
            if (tMs >= rainNext) {
                rainNext = tMs + (320 - speed);
                int i = rnd.nextInt(n);
                if ((rnd.nextInt(4) & 2) != 0) {
                    set(i, base[i * 3], base[i * 3 + 1], 0);
                } else {
                    set(i, base[i * 3], base[i * 3 + 1], base[i * 3 + 2]);
                }
            }
        }

        /** PIXEL_FRACTAL: lit pixels spread outward from the middle columns, all in preset colours. */
        private void pixelFractal(long tMs) {
            if (fractalNext < 0) {
                fractalNext = tMs;
                for (boolean[] row : fractalGrid) {
                    java.util.Arrays.fill(row, false);
                }
                allOff();
            }
            int rows = fractalGrid.length;
            int cols = matrix.length > 0 ? matrix[0].length : 0;
            if (tMs >= fractalNext) {
                fractalNext = tMs + 3000 / scale16by8(qadd8(speed, 16), 16);
                int mid = fractalMid;
                for (int r = 0; r < rows; r++) {
                    for (int l = 0; l < mid - 1; l++) {
                        boolean lit = fractalGrid[r][l];
                        int left = idx(matrixLed, r, l);
                        int right = idx(matrixLed, r, cols - 1 - l);
                        if (left >= 0) {
                            set(left, base[left * 3], base[left * 3 + 1], lit ? base[left * 3 + 2] : 0);
                        }
                        if (right >= 0) {
                            set(right, base[right * 3], base[right * 3 + 1], lit ? base[right * 3 + 2] : 0);
                        }
                        fractalGrid[r][l] = fractalGrid[r][l + 1];
                    }
                    boolean midLit = fractalGrid[r][mid - 1];
                    int midLeft = idx(matrixLed, r, mid - 1);
                    int midRight = idx(matrixLed, r, cols - mid);
                    if (midLeft >= 0) {
                        set(midLeft, base[midLeft * 3], base[midLeft * 3 + 1], midLit ? base[midLeft * 3 + 2] : 0);
                    }
                    if (midRight >= 0) {
                        set(midRight, base[midRight * 3], base[midRight * 3 + 1], midLit ? base[midRight * 3 + 2] : 0);
                    }
                    fractalGrid[r][mid - 1] = rnd.nextInt(4) == 0;
                }
            }
        }
    }
}
