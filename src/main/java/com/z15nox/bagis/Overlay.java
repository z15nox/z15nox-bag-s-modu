package com.z15nox.bagis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Random;

/** Sıradaki ödemeleri tek tek oynatır. Her şey dikdörtgen ve yazıyla çizilir. */
final class Overlay {
    private static final int NORMAL = 0, LAUGH = 1, THANKS = 2, FIREWORKS = 3, JACKPOT = 4, GALAXY = 5;
    private static final long[] DURATIONS = {3000, 5000, 5000, 5000, 8000, 10000};
    private static final int[] COLORS = {0xFF7CE0A0, 0xFFFFD84A, 0xFF5CC8FF, 0xFFFF8A3D, 0xFFFFC400, 0xFFC58CFF};
    private static final int WHITE = 0xFFFFFFFF;

    private final Config config;
    private final ArrayDeque<Parser.Donation> queue = new ArrayDeque<>();
    private Parser.Donation current;
    private long started;
    private int step;

    Overlay(Config config) {
        this.config = config;
    }

    void add(Parser.Donation donation) {
        if (queue.size() < 100) queue.add(donation);
    }

    void clear() {
        queue.clear();
        current = null;
    }

    private int kind(long amount) {
        if (amount >= config.limits[3]) return GALAXY;
        if (amount >= config.limits[2]) return JACKPOT;
        if (amount >= config.limits[1]) return FIREWORKS;
        if (amount >= config.limits[0]) return THANKS;
        return amount == 31 ? LAUGH : NORMAL;
    }

    void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        if (config.panel && !(mc.screen instanceof PanelScreen)) panel(g, mc);

        long now = System.currentTimeMillis();
        if (current == null) {
            current = queue.poll();
            if (current == null) return;
            started = now;
            step = -1;
        }

        int kind = kind(current.amount());
        long duration = DURATIONS[kind];
        long age = now - started;
        if (age >= duration) {
            current = null;
            return;
        }

        sounds(mc, kind, age);
        int w = g.guiWidth();
        int h = g.guiHeight();
        float s = age / 1000f;
        // Büyüyerek girer, küçülerek çıkar.
        float t = Math.min(1f, Math.min(age / 400f, (duration - age) / 400f));
        float pop = 1f - (1f - t) * (1f - t);
        // Minecraft renk kodları: sarı isim, yeşil miktar, beyaz "BAĞIŞLADI", hepsi kalın.
        String who = "§e§l" + current.name().toUpperCase(Locale.ROOT)
                + " §a§l" + compact(current.amount()) + " §f§lBAĞIŞLADI";

        switch (kind) {
            case LAUGH -> laugh(g, mc.font, s, w, h, pop, who);
            case THANKS -> thanks(g, mc.font, s, w, h, pop, who);
            case FIREWORKS -> {
                fireworks(g, s, w, h, 12, 0.38f);
                banner(g, mc.font, null, who, w / 2, h / 4, pop, COLORS[FIREWORKS], w);
            }
            case JACKPOT -> jackpot(g, mc.font, s, w, h, pop, who);
            case GALAXY -> galaxy(g, mc.font, s, w, h, pop, who);
            default -> banner(g, mc.font, null, who, w / 2, 48, pop, COLORS[NORMAL], w);
        }
    }

    // ---- animasyonlar ----

    private void laugh(GuiGraphics g, Font font, float s, int w, int h, float pop, String who) {
        Random random = new Random(started);
        int columns = Math.max(4, w / 55);
        int rows = Math.max(3, h / 55);
        float cellW = (float) w / columns;
        float cellH = (float) h / rows;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < columns; col++) {
                float delay = random.nextFloat() * 1.2f;
                float phase = random.nextFloat() * 6.28f;
                if (s < delay) continue;
                float grow = Math.min(1f, (s - delay) * 4f) * pop;
                int x = (int) ((col + 0.5f) * cellW + Math.sin(s * 9 + phase) * 4);
                int y = (int) ((row + 0.5f) * cellH + Math.abs(Math.sin(s * 7 + phase)) * -6);
                face(g, x, y, (int) (20 * grow));
            }
        }
        banner(g, font, null, who, w / 2, h / 2, pop, COLORS[LAUGH], w);
    }

    /** Gözleri kısık, ağzı açık, gözünden yaş gelen gülen yüz. */
    private void face(GuiGraphics g, int cx, int cy, int r) {
        if (r < 5) return;
        circle(g, cx, cy, r, 0xFF8A5A00);
        circle(g, cx, cy, r - 2, 0xFFFFD83D);
        int eye = r / 3;
        for (int side = -1; side <= 1; side += 2) {
            int ex = cx + side * r * 2 / 5;
            g.fill(ex - eye / 2, cy - r / 3, ex + eye / 2, cy - r / 3 + 2, 0xFF3A2500);
            g.fill(ex - eye / 2 - 1, cy - r / 3 + 2, ex - eye / 2 + 1, cy - r / 3 + 4, 0xFF3A2500);
            g.fill(ex + eye / 2 - 1, cy - r / 3 + 2, ex + eye / 2 + 1, cy - r / 3 + 4, 0xFF3A2500);
            circle(g, cx + side * r * 3 / 4, cy, Math.max(2, r / 5), 0xFF4FC3F7);
        }
        int mouth = r / 2;
        for (int dy = 0; dy <= mouth; dy++) {
            int half = (int) Math.sqrt(mouth * mouth - dy * dy);
            g.fill(cx - half, cy + r / 8 + dy, cx + half, cy + r / 8 + dy + 1, dy < 3 ? WHITE : 0xFF6B1F1F);
        }
    }

    private void thanks(GuiGraphics g, Font font, float s, int w, int h, float pop, String who) {
        Random random = new Random(started);
        for (int i = 0; i < 70; i++) {
            float x = random.nextFloat() * w;
            float speed = 25 + random.nextFloat() * 50;
            float offset = random.nextFloat() * h;
            int y = (int) (h - (offset + s * speed) % (h + 20));
            heart(g, (int) (x + Math.sin(s * 2 + i) * 6), y, i % 3 == 0 ? 2 : 1, i % 2 == 0 ? 0xFFFF5C8A : 0xFF5CC8FF);
        }
        banner(g, font, "TEŞEKKÜRLER!", who, w / 2, h / 3, pop * (1f + 0.04f * Mth.sin(s * 5)), COLORS[THANKS], w);
    }

    private void heart(GuiGraphics g, int x, int y, int u, int color) {
        g.fill(x + u, y, x + 3 * u, y + u, color);
        g.fill(x + 4 * u, y, x + 6 * u, y + u, color);
        g.fill(x, y + u, x + 7 * u, y + 3 * u, color);
        g.fill(x + u, y + 3 * u, x + 6 * u, y + 4 * u, color);
        g.fill(x + 2 * u, y + 4 * u, x + 5 * u, y + 5 * u, color);
        g.fill(x + 3 * u, y + 5 * u, x + 4 * u, y + 6 * u, color);
    }

    private void fireworks(GuiGraphics g, float s, int w, int h, int count, float gap) {
        Random random = new Random(started + 1);
        for (int i = 0; i < count; i++) {
            int cx = (int) (w * (0.08f + random.nextFloat() * 0.84f));
            int cy = (int) (h * (0.12f + random.nextFloat() * 0.55f));
            int color = hsv(random.nextFloat(), 0.7f);
            float local = s - i * gap;
            if (local < 0 || local > 1.6f) continue;
            if (local < 0.3f) {
                // Yükselen roket
                int y = (int) (h - (h - cy) * (local / 0.3f));
                g.fill(cx - 1, y, cx + 1, y + 12, color);
                continue;
            }
            float p = (local - 0.3f) / 1.3f;
            float radius = 85 * (1f - (1f - p) * (1f - p));
            int size = p < 0.6f ? 3 : 2;
            for (int ray = 0; ray < 28; ray++) {
                double angle = ray * Math.PI / 14;
                for (int tail = 0; tail < 3; tail++) {
                    float r = radius * (1f - tail * 0.16f);
                    int x = (int) (cx + Math.cos(angle) * r);
                    int y = (int) (cy + Math.sin(angle) * r + p * p * 30);
                    g.fill(x, y, x + size, y + size, tail == 0 ? WHITE : color);
                }
            }
        }
    }

    /** Makaraların durduğu anlar (sn). Sonuncusu heyecan için daha geç durur. */
    private static final float[] STOPS = {1.7f, 2.5f, 3.6f};

    /** 11x11 piksel semboller: 7, elmas, kiraz, BAR, zil. */
    private static final String[][] SYMBOLS = {
            {"###########", "###########", "##.....####", "......####.", ".....####..", "....####...", "....###....", "...####....", "...###.....", "...###.....", "...###....."},
            {".....#.....", "....###....", "...##o##...", "..##ooo##..", ".##ooooo##.", "##ooooooo##", ".##ooooo##.", "..##ooo##..", "...##o##...", "....###....", ".....#....."},
            {"........gg.", "......gg...", ".....g.g...", "....g...g..", "...g....g..", "..###..###.", ".#o###.o###", ".#####.####", ".#####.####", "..###...##.", "..........."},
            {"...........", "###########", "#.........#", "#oo.o.oo..#", "#o.oo.oo.o#", "#oo.o.oo..#", "#o.oo.oo.o#", "#oo.o.oo.o#", "#.........#", "###########", "..........."},
            {".....#.....", "....###....", "...#o###...", "..#o#####..", "..#o#####..", "..#######..", ".#########.", ".#########.", "###########", "....ooo....", "....ooo...."}
    };
    private static final int[] SYMBOL_MAIN = {0xFFD01030, 0xFF1C8FE0, 0xFFD8102A, 0xFF202028, 0xFFE8A200};
    private static final int[] SYMBOL_EXTRA = {0xFFD01030, 0xFF9FE4FF, 0xFFFF8A9A, 0xFFFFD84A, 0xFFFFF0A0};

    private void jackpot(GuiGraphics g, Font font, float s, int w, int h, float pop, String who) {
        boolean won = s > STOPS[2] + 0.3f;
        g.fill(0, 0, w, h, alpha(0xFF140A00, 0.55f * pop));
        if (won) coins(g, s, w, h, 170);

        // Her duruşta makine kısa ve sert sarsılır; sonuncuda daha güçlü.
        float shakeX = 0;
        float shakeY = 0;
        for (int i = 0; i < 3; i++) {
            float since = s - STOPS[i];
            if (since >= 0 && since < 0.3f) {
                float power = (i == 2 ? 9f : 5f) * (1f - since / 0.3f);
                shakeX = Mth.sin(since * 90) * power * 0.5f;
                shakeY = Mth.cos(since * 75) * power;
            }
        }

        int cx = w / 2;
        int cy = h / 2;
        g.pose().pushMatrix();
        g.pose().translate(cx + shakeX, cy + shakeY);
        g.pose().scale(pop, pop);

        // Gövde
        g.fill(-108, -62, 108, 62, 0xFF6B4A00);
        g.fill(-105, -59, 105, 59, 0xFFD9A400);
        g.fill(-100, -54, 100, 54, 0xFF7A0F1C);
        g.fill(-92, -44, 92, 44, 0xFF2A0508);

        // Kol: ilk anda çekilip geri döner.
        float pull = s < 0.6f ? Mth.sin(s / 0.6f * (float) Math.PI) : 0;
        int knob = (int) (-44 + pull * 60);
        g.fill(108, 4, 120, 16, 0xFF8A8A92);
        g.fill(116, Math.min(knob, 10), 120, Math.max(knob, 10), 0xFFC8C8D0);
        circle(g, 118, knob, 8, 0xFFE0202C);
        circle(g, 116, knob - 3, 2, 0xFFFF9AA0);

        for (int i = 0; i < 3; i++) reel(g, -87 + i * 60, i, s);

        // Kazanç çizgisi
        boolean blink = won && ((int) (s * 6)) % 2 == 0;
        g.fill(-100, -1, -92, 1, blink ? WHITE : 0xFFFFD84A);
        g.fill(92, -1, 100, 1, blink ? WHITE : 0xFFFFD84A);
        if (won) g.fill(-92, -1, 92, 1, alpha(blink ? WHITE : 0xFFFFD84A, 0.8f));

        // Işıklar
        for (int i = 0; i < 17; i++) {
            boolean lit = (i + (int) (s * (won ? 9 : 3))) % 2 == 0;
            int color = lit ? 0xFFFFF6B0 : 0xFF9A5A00;
            circle(g, -96 + i * 12, -52, 2, color);
            circle(g, -96 + i * 12, 51, 2, color);
        }
        g.pose().popMatrix();

        // Son makara durduğunda tek seferlik parlama
        float since = s - STOPS[2];
        if (since >= 0 && since < 0.4f) g.fill(0, 0, w, h, alpha(0xFFFFE9A0, 0.45f * (1f - since / 0.4f)));

        if (won) {
            fireworks(g, s - STOPS[2] - 0.3f, w, h, 10, 0.35f);
            float slam = Math.max(0f, 1f - (s - STOPS[2] - 0.3f) * 5f);
            float beat = 1f + slam * 1.2f + 0.06f * Mth.sin(s * 9);
            text(g, font, "§lJACKPOT!", cx, cy - 88, fit(font, "§lJACKPOT!", 4.5f, w) * beat * pop,
                    hsv(0.1f + 0.05f * Mth.sin(s * 6), 0.9f));
        }
        text(g, font, who, cx, cy + 82, fit(font, who, 2f, w) * pop, WHITE);
    }

    /** Tek makara: semboller aşağı akar, süresi dolunca 7 ortada aniden kilitlenir. */
    private void reel(GuiGraphics g, int x, int index, float s) {
        int width = 54;
        int half = 40;
        int cell = 52;
        g.fill(x, -half, x + width, half, 0xFFF4F0E2);

        float left = STOPS[index] - s;
        // position, sembol şeridinde ortadaki yerdir; 5'in katları 7'ye denk gelir.
        float position;
        if (left > 0) {
            position = -left * (13f + index);
        } else {
            float since = -left;
            position = since < 0.22f ? Mth.sin(since / 0.22f * (float) Math.PI) * 0.13f : 0f;
        }
        int base = Mth.floor(position);
        for (int k = base - 1; k <= base + 2; k++) {
            int symbol = Math.floorMod(k, SYMBOLS.length);
            int center = Math.round((position - k) * cell);
            if (left > 0) {
                // Hareket izi
                symbol(g, symbol, x + 5, center - 22 - 9, half, 0.22f);
                symbol(g, symbol, x + 5, center - 22 - 18, half, 0.10f);
                symbol(g, symbol, x + 5, center - 22, half, 0.75f);
            } else {
                symbol(g, symbol, x + 5, center - 22, half, 1f);
            }
        }
        // Silindir gölgesi
        for (int i = 0; i < 5; i++) {
            int shade = alpha(0xFF000000, 0.34f - i * 0.07f);
            g.fill(x, -half + i * 4, x + width, -half + i * 4 + 4, shade);
            g.fill(x, half - i * 4 - 4, x + width, half - i * 4, shade);
        }
    }

    /** Sembolü makara penceresinin dışına taşmayacak şekilde çizer. */
    private void symbol(GuiGraphics g, int index, int x, int top, int half, float opacity) {
        String[] rows = SYMBOLS[index];
        for (int row = 0; row < rows.length; row++) {
            int y1 = Math.max(-half, top + row * 4);
            int y2 = Math.min(half, top + row * 4 + 4);
            if (y1 >= y2) continue;
            for (int col = 0; col < rows[row].length(); col++) {
                char pixel = rows[row].charAt(col);
                if (pixel == '.') continue;
                int color = pixel == 'g' ? 0xFF2E8B2E : pixel == 'o' ? SYMBOL_EXTRA[index] : SYMBOL_MAIN[index];
                g.fill(x + col * 4, y1, x + col * 4 + 4, y2, alpha(color, opacity));
            }
        }
    }

    private void galaxy(GuiGraphics g, Font font, float s, int w, int h, float pop, String who) {
        g.fill(0, 0, w, h, alpha(0xFF07031A, 0.8f * pop));
        int cx = w / 2;
        int cy = h / 2;

        Random random = new Random(started);
        for (int i = 0; i < 220; i++) {
            int x = random.nextInt(Math.max(1, w));
            int y = random.nextInt(Math.max(1, h));
            float light = 0.6f + 0.4f * Mth.sin(s * 3 + i);
            g.fill(x, y, x + (i % 11 == 0 ? 2 : 1), y + (i % 11 == 0 ? 2 : 1), alpha(WHITE, light * pop));
        }
        // Dönen sarmal kollar
        float reach = Math.min(w, h) * 0.75f;
        for (int arm = 0; arm < 4; arm++) {
            for (int i = 0; i < 110; i++) {
                float f = i / 110f;
                double angle = arm * Math.PI / 2 + f * 5.5 + s * 0.8;
                float r = 10 + f * reach;
                int x = (int) (cx + Math.cos(angle) * r + (random.nextFloat() - 0.5f) * 14);
                int y = (int) (cy + Math.sin(angle) * r * 0.6f + (random.nextFloat() - 0.5f) * 10);
                int size = 2 + (int) ((1f - f) * 3);
                g.fill(x, y, x + size, y + size, alpha(hsv(0.55f + f * 0.35f, 0.7f), pop));
            }
        }
        for (int r = 34; r > 0; r -= 6) circle(g, cx, cy, r, alpha(0xFFE9C8FF, 0.16f * pop));
        // Kayan yıldızlar
        for (int i = 0; i < 6; i++) {
            float p = (s * 0.7f + i * 0.37f) % 1.4f;
            if (p > 1f) continue;
            int x = (int) (w * ((i * 0.23f) % 1f) + p * w * 0.45f);
            int y = (int) (h * ((i * 0.17f) % 0.6f) + p * h * 0.4f);
            for (int tail = 0; tail < 14; tail++) {
                g.fill(x - tail * 4, y - tail * 2, x - tail * 4 + 3, y - tail * 2 + 2, alpha(WHITE, (1f - tail / 14f) * pop));
            }
        }
        if (s > 2f) fireworks(g, s - 2f, w, h, 18, 0.4f);

        int color = hsv(s * 0.5f % 1f, 0.8f);
        g.fill(0, 0, w, 4, color);
        g.fill(0, h - 4, w, h, color);
        g.fill(0, 4, 4, h - 4, color);
        g.fill(w - 4, 4, w, h - 4, color);

        wave(g, font, who.replaceAll("§.", ""), cx, cy, 4f * pop, s, w);
    }

    /** Harf harf renk değiştiren, dalgalanan ve titreyen yazı. */
    private void wave(GuiGraphics g, Font font, String value, int cx, int cy, float size, float s, int w) {
        float scale = fit(font, "§l" + value, size, w - 20);
        if (scale <= 0) return;
        float x = -font.width("§l" + value) / 2f;
        for (int i = 0; i < value.length(); i++) {
            String letter = "§l" + value.charAt(i);
            float jx = Mth.sin(s * 47 + i * 2) * 1.2f;
            float jy = Mth.sin(s * 6 + i * 0.6f) * 3 + Mth.sin(s * 53 + i) * 1.2f;
            g.pose().pushMatrix();
            g.pose().translate(cx + (x + jx) * scale, cy + jy * scale);
            g.pose().scale(scale, scale);
            g.drawString(font, letter, 0, -4, hsv((s * 0.6f + i * 0.06f) % 1f, 0.75f));
            g.pose().popMatrix();
            x += font.width(letter);
        }
    }

    // ---- ortak parçalar ----

    /** title null ise yalnızca ödeme yazısı gösterilir. */
    private void banner(GuiGraphics g, Font font, String title, String who, int cx, int cy, float pop, int color, int w) {
        int titleWidth = title == null ? 0 : font.width(title);
        int half = Math.max(90, Math.max(titleWidth, font.width(who)) / 2 + 24);
        int tall = title == null ? 13 : 20;
        float scale = Math.min(1.8f, (w - 10) / (2f * half)) * pop;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.fill(-half, -tall, half, tall, 0xE8101018);
        g.fill(-half, -tall, half, -tall + 2, color);
        g.fill(-half, tall - 2, half, tall, color);
        if (title == null) {
            g.drawCenteredString(font, who, 0, -4, WHITE);
        } else {
            g.drawCenteredString(font, title, 0, -11, color);
            g.drawCenteredString(font, who, 0, 4, WHITE);
        }
        g.pose().popMatrix();
    }

    /** 31, 10K, 1,5M, 2B gibi kısa yazım; fazla basamaklar aşağı yuvarlanır. */
    static String compact(long n) {
        long unit = n >= 1_000_000_000L ? 1_000_000_000L : n >= 1_000_000L ? 1_000_000L : n >= 1_000L ? 1_000L : 1L;
        String suffix = unit == 1_000_000_000L ? "B" : unit == 1_000_000L ? "M" : unit == 1_000L ? "K" : "";
        return BigDecimal.valueOf(n).divide(BigDecimal.valueOf(unit), 2, RoundingMode.DOWN)
                .stripTrailingZeros().toPlainString().replace('.', ',') + suffix;
    }

    private void text(GuiGraphics g, Font font, String value, int cx, int cy, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.drawCenteredString(font, value, 0, -4, color);
        g.pose().popMatrix();
    }

    private static float fit(Font font, String value, float wanted, int w) {
        return Math.min(wanted, (w - 10f) / Math.max(1, font.width(value)));
    }

    private void coins(GuiGraphics g, float s, int w, int h, int count) {
        Random random = new Random(started + 2);
        for (int i = 0; i < count; i++) {
            int x = random.nextInt(Math.max(1, w));
            float speed = 90 + random.nextFloat() * 110;
            float offset = random.nextFloat() * (h + 20);
            int y = (int) ((offset + s * speed) % (h + 20)) - 10;
            int half = 1 + (int) (Math.abs(Math.sin(s * 6 + i)) * 3);
            g.fill(x - half, y - 4, x + half, y + 4, 0xFFB8860B);
            g.fill(x - half + 1, y - 3, x + half - 1, y + 3, 0xFFFFD84A);
        }
    }

    private void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private static int hsv(float hue, float saturation) {
        return 0xFF000000 | Mth.hsvToRgb(hue, saturation, 1f);
    }

    private static int alpha(int color, float a) {
        return ((int) (Mth.clamp(a, 0f, 1f) * 255) << 24) | (color & 0x00FFFFFF);
    }

    private void panel(GuiGraphics g, Minecraft mc) {
        int x = config.panelX;
        int y = config.panelY;
        String[] rows = {"31 → Gülme", number(config.limits[0]) + "+ → Teşekkür", number(config.limits[1]) + "+ → Havai fişek",
                number(config.limits[2]) + "+ → Jackpot", number(config.limits[3]) + "+ → Galaksi"};
        g.fill(x, y, x + 120, y + 18 + rows.length * 11, 0x90000000);
        g.drawString(mc.font, "z15nox pay modu", x + 6, y + 5, WHITE);
        for (int i = 0; i < rows.length; i++) g.drawString(mc.font, rows[i], x + 6, y + 18 + i * 11, COLORS[i + 1]);
    }

    private static String number(long n) {
        if (n >= 1_000_000 && n % 1_000_000 == 0) return n / 1_000_000 + "m";
        if (n >= 1_000 && n % 1_000 == 0) return n / 1_000 + "k";
        return Long.toString(n);
    }

    // ---- sesler ----

    /** Her animasyonun kendi ritmi var; step aynı sesin tekrar çalmasını önler. */
    private void sounds(Minecraft mc, int kind, long age) {
        int next = switch (kind) {
            case LAUGH -> (int) (age / 900);
            case FIREWORKS -> (int) (age / 380);
            // Yüzler: kaç makara durdu. Kalan basamaklar: dönerken tık sesi.
            case JACKPOT -> {
                float t = age / 1000f;
                int stopped = t >= STOPS[2] ? 3 : t >= STOPS[1] ? 2 : t >= STOPS[0] ? 1 : 0;
                yield t >= STOPS[2] + 0.3f ? 400 : stopped * 100 + (stopped < 3 ? (int) (age / 100) : 0);
            }
            case GALAXY -> age < 2000 ? 0 : 1 + (int) ((age - 2000) / 800);
            default -> 0;
        };
        if (next == step) return;
        boolean first = step < 0;
        int previous = step;
        step = next;
        switch (kind) {
            case LAUGH -> play(mc, SoundEvents.WITCH_CELEBRATE, 1.2f);
            case THANKS -> play(mc, SoundEvents.PLAYER_LEVELUP, 1f);
            case FIREWORKS -> play(mc, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f);
            case JACKPOT -> {
                if (next == 400) play(mc, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
                else if (!first && next / 100 != previous / 100) play(mc, SoundEvents.ANVIL_LAND, 0.8f); // DANK
                else play(mc, SoundEvents.LEVER_CLICK, 1.8f);
            }
            case GALAXY -> play(mc, first ? SoundEvents.END_PORTAL_SPAWN
                    : next == 1 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f);
            default -> play(mc, SoundEvents.EXPERIENCE_ORB_PICKUP, 1f);
        }
    }

    private void play(Minecraft mc, SoundEvent sound, float pitch) {
        if (!config.sound) return;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, Mth.clamp(config.volume, 0f, 1f)));
    }
}
