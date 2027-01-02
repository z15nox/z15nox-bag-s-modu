package com.z15nox.bagis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Sıradaki ödemeleri tek tek oynatır. Her şey dikdörtgen ve yazıyla çizilir. */
final class Overlay {
    private static final int NORMAL = 0, LAUGH = 1, THANKS = 2, FIREWORKS = 3, JACKPOT = 4, GALAXY = 5, HALAY = 6;
    // Müzik 144 BPM; bir takla tam 3 vuruş sürer.
    private static final float HALAY_END = 5f, JUMP = 1.25f, FINALE = 13.75f, BEATS_PER_SECOND = 2.4f;
    private static final long[] DURATIONS = {3000, 4100, 5000, 5000, 8000, 10000, 15000};
    private static final int[] COLORS = {0xFF7CE0A0, 0xFFFFD84A, 0xFF5CC8FF, 0xFFFF8A3D, 0xFFFFC400, 0xFFC58CFF, 0xFFFF4D6D};
    private static final int WHITE = 0xFFFFFFFF;

    private static final Identifier GALAXY_TEXTURE =
            Identifier.fromNamespaceAndPath("z15nox_bagis", "textures/gui/galaxy.png");
    private static final SoundEvent LAUGH_SOUND = sound("laugh"), COIN_SOUND = sound("coin"),
            FIREWORK_SOUND = sound("firework"), SPIN_SOUND = sound("spin"), WIN_SOUND = sound("win"), GALAXY_SOUND = sound("galaxy"),
            HALAY_SOUND = sound("halay");

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("z15nox_bagis", name));
    }

    private final Config config;
    private final List<SimpleSoundInstance> playing = new ArrayList<>();
    private final ArrayDeque<Parser.Donation> queue = new ArrayDeque<>();
    private Parser.Donation current;
    private long started;
    private int step;
    private PlayerInfo sender;

    Overlay(Config config) {
        this.config = config;
    }

    void add(Parser.Donation donation) {
        if (queue.size() < 100) queue.add(donation);
    }

    void clear() {
        for (SimpleSoundInstance sound : playing) Minecraft.getInstance().getSoundManager().stop(sound);
        playing.clear();
        queue.clear();
        current = null;
    }

    private int kind(long amount) {
        if (amount >= config.halayLimit) return HALAY;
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
            sender = null;
            playing.clear();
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
        String who = "§e§l" + current.name()
                + " §a§l" + compact(current.amount()).toLowerCase(Locale.ROOT) + " §f§lbağışladı";

        switch (kind) {
            case LAUGH -> laugh(g, s, w, h);
            case THANKS -> thanks(g, s, w, h, pop);
            case FIREWORKS -> {
                impact(g, s, w / 2, 32, w, h, COLORS[FIREWORKS]);
                fireworks(g, s, w, h, 22, 0.2f);
                fireworks(g, s - 0.9f, w, h, 14, 0.27f);
                confetti(g, s - 2f, w, h, 110);
            }
            case JACKPOT -> jackpot(g, mc.font, s, w, h, pop);
            case GALAXY -> galaxy(g, s, w, h, pop);
            case HALAY -> halay(g, mc, s, w, h, pop);
            default -> {
                impact(g, s, w / 2, 32, w, h, COLORS[NORMAL]);
                confetti(g, s, w, h, 30);
            }
        }
        box(g, mc, kind, who, s, w, pop);
    }

    // ---- animasyonlar ----

    private void laugh(GuiGraphics g, float s, int w, int h) {
        impact(g, s, w / 2, 32, w, h, COLORS[LAUGH]);
        confetti(g, s, w, h, 60);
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

    private void thanks(GuiGraphics g, float s, int w, int h, float pop) {
        rays(g, s, w / 2, 44, w, pop, COLORS[THANKS]);
        impact(g, s, w / 2, 44, w, h, COLORS[THANKS]);
        confetti(g, s, w, h, 90);
        Random random = new Random(started);
        for (int i = 0; i < 90; i++) {
            float x = random.nextFloat() * w;
            float speed = 25 + random.nextFloat() * 50;
            float offset = random.nextFloat() * h;
            int y = (int) (h - (offset + s * speed) % (h + 20));
            heart(g, (int) (x + Math.sin(s * 2 + i) * 6), y, i % 3 == 0 ? 2 : 1, i % 2 == 0 ? 0xFFFF5C8A : 0xFF5CC8FF);
        }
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

    private void jackpot(GuiGraphics g, Font font, float s, int w, int h, float pop) {
        boolean won = s > STOPS[2] + 0.3f;
        g.fill(0, 0, w, h, alpha(0xFF140A00, 0.55f * pop));
        rays(g, s, w / 2, h / 2, w, pop, won ? hsv(s * 0.4f % 1f, 0.7f) : 0xFFFFC400);
        if (won) {
            coins(g, s, w, h, 240);
            confetti(g, s - STOPS[2], w, h, 160);
            impact(g, s - STOPS[2], w / 2, h / 2, w, h, 0xFFFFD84A);
        }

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
        int cy = h / 2 + 30;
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
            text(g, font, "§lJackpot!", cx, cy - 82, fit(font, "§lJackpot!", 3.4f, w) * beat * pop,
                    hsv(0.1f + 0.05f * Mth.sin(s * 6), 0.9f));
        }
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

    private void galaxy(GuiGraphics g, float s, int w, int h, float pop) {
        g.fill(0, 0, w, h, alpha(0xFF02010A, 0.92f * pop));
        int cx = w / 2;
        int cy = h / 2 + 18;
        float radius = Math.min(w * 0.46f, h * 0.8f);

        Random random = new Random(started);
        for (int i = 0; i < 260; i++) {
            int x = random.nextInt(Math.max(1, w));
            int y = random.nextInt(Math.max(1, h));
            float light = 0.55f + 0.45f * Mth.sin(s * 3 + i);
            int size = i % 17 == 0 ? 2 : 1;
            g.fill(x, y, x + size, y + size, alpha(WHITE, light * pop));
        }

        // Disk: önce ekranda yatır ve basıklaştır, sonra kendi düzleminde döndür (3B görünüm).
        float appear = pop * Math.min(1f, s / 1.5f);
        int size = (int) (Math.min(w * 1.05f, h * 1.75f) * (0.7f + 0.3f * Math.min(1f, s / 2f) + s * 0.008f));
        for (int i = 6; i >= 1; i--) circle(g, cx, cy, size * i / 40, alpha(0xFF6A50D0, 0.025f * appear));
        disk(g, cx, cy, size, -s * 0.22f, appear);
        // Kalınlık hissi için soluk ikinci katman
        disk(g, cx, cy + 3, (int) (size * 1.08f), -s * 0.17f + 0.35f, appear * 0.3f);
        for (int i = 8; i >= 1; i--) circle(g, cx, cy, i * size / 260, alpha(0xFFFFE2B0, 0.07f * appear));

        // Ara sıra geçen kayan yıldız
        for (int i = 0; i < 3; i++) {
            float p = (s * 0.55f + i * 0.47f) % 1.5f;
            if (p > 1f) continue;
            int x = (int) (w * (0.05f + i * 0.3f) + p * w * 0.35f);
            int y = (int) (h * (0.2f + i * 0.22f) + p * h * 0.25f);
            for (int tail = 0; tail < 16; tail++) {
                g.fill(x - tail * 4, y - tail * 2, x - tail * 4 + 3, y - tail * 2 + 2, alpha(WHITE, (1f - tail / 16f) * pop));
            }
        }
        impact(g, s, cx, cy, w, h, 0xFFE9C8FF);
    }

    private void disk(GuiGraphics g, int cx, int cy, int size, float spin, float opacity) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(-0.28f);
        g.pose().scale(1f, 0.48f);
        g.pose().rotate(spin);
        g.blit(RenderPipelines.GUI_TEXTURED, GALAXY_TEXTURE, -size / 2, -size / 2, 0f, 0f, size, size, size, size,
                alpha(WHITE, opacity));
        g.pose().popMatrix();
    }

    // ---- 20m+: halay ve takla ----

    private void halay(GuiGraphics g, Minecraft mc, float s, int w, int h, float pop) {
        findSender(mc);
        Dancer dancer = sender == null ? new Dancer(null, false)
                : new Dancer(sender.getSkin().body().texturePath(), sender.getSkin().model().name().equals("SLIM"));
        boolean drop = s >= HALAY_END;
        float beat = drop ? (s - HALAY_END) * BEATS_PER_SECOND : s * BEATS_PER_SECOND;
        float pulse = (float) Math.exp(-(beat - (int) beat) * 5f); // her vuruşta 1'e çıkıp söner
        int floor = (int) (h * 0.88f);
        float u = Math.min(h / 110f, w / 210f);

        stage(g, s, w, h, floor, pop, pulse, drop);

        if (!drop) {
            line(g, dancer, s + 0.2f, w / 2f, floor - h * 3 / 10, u * 0.75f * pop, 7, 0.6f); // arka sıra
            line(g, dancer, s, w / 2f + Mth.sin(s * (float) Math.PI / 2f) * w * 0.07f, floor, u * 1.3f * pop, 5, 1f);
            confetti(g, s, w, h, 90);
        } else if (s < FINALE) {
            flames(g, s - HALAY_END, w, floor, h);
            flips(g, dancer, s - HALAY_END, w, h, floor, u * pop);
            impact(g, s - HALAY_END, w / 2, h / 2, w, h, 0xFFFFD84A);
            coins(g, s, w, h, 70);
            confetti(g, s - HALAY_END, w, h, 140);
            confetti(g, s - 10f, w, h, 140);
            fireworks(g, s - HALAY_END, w, h, 18, 0.45f);
        } else {
            finale(g, mc.font, dancer, s - FINALE, w, h, floor, u * pop);
        }
        shout(g, mc.font, "§l" + compact(config.halayLimit).toLowerCase(Locale.ROOT) + " at, sen de oynat!",
                w / 2, h - 10, 1.5f, s + 0.3f, w);
    }

    /** Karanlık sahne: ekolayzır, spot ışıkları, lazerler ve ritimle parlayan zemin. */
    private void stage(GuiGraphics g, float s, int w, int h, int floor, float pop, float pulse, boolean drop) {
        g.fill(0, 0, w, h, alpha(0xFF0B0216, 0.86f * pop));

        int bars = 32;
        for (int i = 0; i < bars; i++) {
            float level = 0.25f + 0.75f * Math.abs(Mth.sin(i * 1.7f + s * 5f) * Mth.sin(i * 0.43f + s * 2.3f));
            int top = floor - (int) (h * 0.38f * level * (0.55f + 0.45f * pulse));
            int x = i * w / bars;
            int color = hsv((i / (float) bars + s * 0.1f) % 1f, 0.85f);
            for (int y = floor - 5; y > top; y -= 6) g.fill(x + 1, y, (i + 1) * w / bars - 1, y + 4, alpha(color, 0.28f * pop));
        }

        for (int i = 0; i < 4; i++) {
            g.pose().pushMatrix();
            g.pose().translate(w * (0.125f + i * 0.25f), -10);
            g.pose().rotate(Mth.sin(s * 2.1f + i * 1.9f) * 0.6f);
            int light = hsv((s * 0.15f + i * 0.25f) % 1f, 0.7f);
            for (int layer = 1; layer <= 3; layer++) {
                g.fill(-7 * layer, 0, 7 * layer, h + 60, alpha(light, (0.04f + 0.05f * pulse) * pop));
            }
            g.pose().popMatrix();
        }
        if (drop) { // iki köşeden tarayan lazerler
            for (int side = 0; side < 2; side++) {
                for (int i = 0; i < 5; i++) {
                    g.pose().pushMatrix();
                    g.pose().translate(side == 0 ? 0 : w, 0);
                    float angle = 0.25f + i * 0.2f + 0.18f * Mth.sin(s * 3f + i);
                    g.pose().rotate(side == 0 ? angle : (float) Math.PI - angle);
                    g.fill(0, -1, w, 1, alpha(side == 0 ? 0xFF35FF9A : 0xFFFF35D0, 0.45f * pop));
                    g.pose().popMatrix();
                }
            }
        }

        int tile = Math.max(12, w / 20);
        for (int i = 0; i * tile < w; i++) {
            int color = hsv((i * 0.09f + (int) (s * BEATS_PER_SECOND) * 0.13f) % 1f, 0.85f);
            g.fill(i * tile, floor, i * tile + tile - 1, h, alpha(color, (0.35f + 0.45f * pulse) * pop));
            g.fill(i * tile, floor, i * tile + tile - 1, floor + 2, alpha(color, pop));
        }
    }

    /** İnişlerde sahnenin iki yanından fışkıran alev sütunları. */
    private void flames(GuiGraphics g, float s, int w, int floor, int h) {
        float since = (s % JUMP) - 1.0f;
        if (since < 0) since += s >= JUMP ? JUMP : 10f;
        if (since > 0.55f) return;
        float power = since < 0.12f ? since / 0.12f : 1f - (since - 0.12f) / 0.43f;
        Random random = new Random((long) (s * 30));
        for (float at : new float[] {0.04f, 0.28f, 0.72f, 0.96f}) {
            int x = (int) (w * at);
            int height = (int) (h * 0.55f * power);
            for (int i = 0; i < 46; i++) {
                float f = random.nextFloat();
                int fx = x + (int) ((random.nextFloat() - 0.5f) * (10 + f * 26));
                int fy = floor - (int) (f * height);
                int size = 2 + (int) ((1f - f) * 6);
                int color = f < 0.3f ? 0xFFFFF3A0 : f < 0.65f ? 0xFFFF9A1F : 0xFFE8331C;
                g.fill(fx - size / 2, fy - size, fx + size / 2 + 1, fy, alpha(color, power * (1f - f * 0.5f)));
            }
        }
    }

    /** Son kare: dev miktar damgası ve kollar havada zafer pozu. */
    private void finale(GuiGraphics g, Font font, Dancer dancer, float s, int w, int h, int floor, float u) {
        rays(g, s * 3f, w / 2, h / 2, w, 1f, 0xFFFFD84A);
        line(g, dancer, s, w * 0.15f, floor, u * 0.75f, 3, 1f);
        line(g, dancer, s + 0.2f, w * 0.85f, floor, u * 0.75f, 3, 1f);

        g.pose().pushMatrix();
        g.pose().translate(w / 2f, floor);
        g.pose().scale(u * 1.6f, u * 1.6f);
        float wave = Mth.sin(s * 18f) * 0.18f;
        dancer.draw(g, new Dancer.Pose(2.6f + wave, 2.6f - wave, 0f, 0f, Mth.sin(s * 5f) * 0.6f, 0f, 0f), 1f);
        g.pose().popMatrix();

        String stamp = "§l" + compact(config.halayLimit) + "!";
        float slam = 1f + 3f * Math.max(0f, 1f - s / 0.22f);
        shout(g, font, stamp, w / 2, (int) (h * 0.32f), 6f * slam, s, w);
        impact(g, s - 0.15f, w / 2, (int) (h * 0.32f), w, h, 0xFFFFD84A);
        fireworks(g, s + 0.3f, w, h, 12, 0.08f);
        coins(g, s, w, h, 220);
        confetti(g, s, w, h, 220);
    }

    /** Omuz omuza halay: vuruşa göre sekme, ayak atma ve arada çökme. En soldaki mendil sallar. */
    private void line(GuiGraphics g, Dancer dancer, float s, float cx, int floor, float u, int count, float opacity) {
        float beat = s * BEATS_PER_SECOND;
        int step = (int) beat;
        float swing = Mth.sin((beat - step) * (float) Math.PI);
        float squat = step % 8 >= 6 ? swing * 4f : 0f;
        for (int i = 0; i < count; i++) {
            g.pose().pushMatrix();
            g.pose().translate(cx + (i - (count - 1) / 2f) * 17f * u, floor);
            g.pose().scale(u, u);
            // Girişte dansçılar sırayla yukarıdan düşer.
            float fall = s < HALAY_END ? Math.max(0f, 1f - (s - i * 0.08f) / 0.35f) : 0f;
            g.pose().translate(0, -swing * 3f + squat - fall * fall * 120f);
            g.pose().rotate(Mth.sin(beat * (float) Math.PI / 2f) * 0.09f);
            float kickLeft = step % 2 == 0 ? swing * 0.8f : 0f;
            float kickRight = step % 2 == 1 ? swing * 0.8f : 0f;
            float left = i == 0 ? 2.6f + Mth.sin(s * 14) * 0.25f : 1.45f;
            float yaw = 0.45f * Mth.sin(beat * (float) Math.PI / 4f);
            dancer.draw(g, new Dancer.Pose(left, i == count - 1 ? 0.5f + swing * 0.3f : 1.45f,
                    kickLeft * 1.3f, kickRight * 1.3f, yaw, 0f, 0f), opacity);
            if (i == 0) { // mendil: elin ucunda döner
                int handX = (int) (-6 - Mth.sin(left) * 10);
                int handY = (int) (-22 + Mth.cos(left) * 10);
                g.pose().pushMatrix();
                g.pose().translate(handX, handY);
                g.pose().rotate(s * 11f);
                g.fill(0, -2, 9, 3, 0xFFFF2D4A);
                g.fill(6, -3, 10, 4, 0xFFFF7A8C);
                g.pose().popMatrix();
            }
            g.pose().popMatrix();
        }
    }

    /** Her 1,25 saniyede bir takla; her üçüncüsü ve sonuncusu çift takla. */
    private void flips(GuiGraphics g, Dancer dancer, float s, int w, int h, int floor, float u) {
        int jump = Math.min(6, (int) (s / JUMP));
        float phase = s - jump * JUMP;
        float big = u * 1.5f;
        // Kenarlarda halay devam eder.
        line(g, dancer, s, w * 0.14f, floor, u * 0.6f, 3, 1f);
        line(g, dancer, s + 0.25f, w * 0.86f, floor, u * 0.6f, 3, 1f);

        if (phase >= 1.0f) { // yere iniş: şok dalgası
            impact(g, phase - 1.0f, w / 2, floor, w, h, hsv(jump * 0.17f % 1f, 0.7f));
        }
        for (int ghost = 3; ghost >= 0; ghost--) { // arkasında iz bırakır
            float p = phase - ghost * 0.05f;
            float air = Mth.clamp((p - 0.2f) / 0.8f, 0f, 1f);
            if (ghost > 0 && (air <= 0f || air >= 1f)) continue;
            float height = Mth.sin(air * (float) Math.PI) * h * 0.16f;
            float turns = jump % 3 == 2 || jump == 6 ? 2f : 1f;
            float eased = air * air * (3f - 2f * air);
            float angle = eased * turns * (float) Math.PI * 2f * (jump % 2 == 0 ? 1f : -1f);
            // Sıçramadan önce ve inince hafif çöker.
            float squash = p < 0.2f ? 1f - 0.18f * Mth.sin(p / 0.2f * (float) Math.PI)
                    : p > 1.0f ? 1f - 0.22f * Mth.sin((p - 1.0f) / 0.25f * (float) Math.PI) : 1f;

            g.pose().pushMatrix();
            g.pose().translate(w / 2f, floor - height - 16 * big * squash);
            g.pose().scale(big, big * squash);
            g.pose().translate(0, 16);
            float arms = 0.4f + Mth.sin(air * (float) Math.PI) * 2.2f;
            float legs = Mth.sin(air * (float) Math.PI) * 0.6f;
            boolean side = jump % 4 == 2; // yana takla
            float yaw = (jump % 2 == 0 ? 0.75f : -0.75f) + Mth.sin(s * 2f) * 0.2f;
            dancer.draw(g, new Dancer.Pose(arms, arms, legs, -legs, yaw, side ? 0f : angle, side ? angle : 0f),
                    ghost == 0 ? 1f : 0.28f - ghost * 0.06f);
            g.pose().popMatrix();
        }
    }

    /** Gökkuşağı renkli, bütün olarak titreyen başlık. */
    private void shout(GuiGraphics g, Font font, String value, int cx, int cy, float size, float s, int w) {
        g.pose().pushMatrix();
        g.pose().translate(cx + Mth.sin(s * 67) * 2.2f, cy + Mth.cos(s * 83) * 2f);
        float scale = fit(font, value, size, w - 20);
        g.pose().scale(scale, scale);
        g.drawCenteredString(font, value, 0, -4, hsv(s * 0.7f % 1f, 0.75f));
        g.pose().popMatrix();
    }

    // ---- ortak parçalar ----

    /** Yazı ilk çeyrek saniyede büyükten küçüğe "çakılır". */
    private static float slam(float s) {
        return s < 0.25f ? 1f + 1.2f * (1f - Math.max(0f, s) / 0.25f) : 1f;
    }

    /** Tek seferlik parlama, genişleyen halka ve saçılan kıvılcımlar. */
    private void impact(GuiGraphics g, float s, int cx, int cy, int w, int h, int color) {
        if (s < 0 || s > 0.9f) return;
        float p = s / 0.9f;
        if (s < 0.35f) g.fill(0, 0, w, h, alpha(color, 0.35f * (1f - s / 0.35f)));
        float radius = 20 + 260 * (1f - (1f - p) * (1f - p));
        int size = 2 + (int) (4 * (1f - p));
        for (int i = 0; i < 72; i++) {
            double angle = i * Math.PI / 36;
            int x = (int) (cx + Math.cos(angle) * radius);
            int y = (int) (cy + Math.sin(angle) * radius);
            g.fill(x, y, x + size, y + size, alpha(color, 1f - p));
            if (i % 3 == 0) {
                int sx = (int) (cx + Math.cos(angle + 0.04) * radius * 1.35f);
                int sy = (int) (cy + Math.sin(angle + 0.04) * radius * 1.35f);
                g.fill(sx, sy, sx + 2, sy + 2, alpha(WHITE, 1f - p));
            }
        }
    }

    /** Yavaşça dönen ışık huzmeleri. */
    private void rays(GuiGraphics g, float s, int cx, int cy, int length, float pop, int color) {
        for (int i = 0; i < 14; i++) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().rotate((float) (i * Math.PI / 7) + s * 0.7f);
            g.fill(20, -3, (int) (length * pop), 3, alpha(color, 0.13f));
            g.fill(60, -8, (int) (length * pop), 8, alpha(color, 0.08f));
            g.pose().popMatrix();
        }
    }

    /** Alt köşelerdeki iki toptan fırlayıp yerçekimiyle düşen konfetiler. */
    private void confetti(GuiGraphics g, float s, int w, int h, int count) {
        if (s < 0) return;
        Random random = new Random(started + 7);
        for (int i = 0; i < count; i++) {
            boolean left = i % 2 == 0;
            float vx = (0.1f + random.nextFloat() * 0.45f) * w * (left ? 1 : -1);
            float vy = -(0.7f + random.nextFloat() * 0.8f) * h;
            int color = hsv(random.nextFloat(), 0.75f);
            float t = s - random.nextFloat() * 0.5f;
            if (t < 0) continue;
            float drag = (1f - (float) Math.exp(-1.6f * t)) / 1.6f;
            int x = (int) ((left ? 0 : w) + vx * drag * 1.6f);
            int y = (int) (h + vy * drag * 1.7f + h * 0.22f * t * t);
            if (y > h) continue;
            int width = 1 + (int) (Math.abs(Mth.sin(t * 9 + i)) * 4);
            g.fill(x, y, x + width, y + 3, color);
        }
    }

    /** Mesaj kutusu: solda yazı, sağda gönderenin kafası. 100k ve üstünde gökkuşağı. */
    private void box(GuiGraphics g, Minecraft mc, int kind, String who, float s, int w, float pop) {
        Font font = mc.font;
        String title = kind == THANKS ? "§lTeşekkürler!" : null;
        int textWidth = font.width(who);
        if (title != null) textWidth = Math.max(textWidth, font.width(title));
        int face = kind == LAUGH ? 28 : 0;
        int head = 20;
        int tall = title == null ? 14 : 18;
        int half = (8 + textWidth + face + 8 + head + 6) / 2;

        // Jackpot yazısına yer kalsın diye o kademede kutu daha küçük.
        float base = Math.min(kind == JACKPOT ? 0.95f : 1.15f, (w - 10) / (2f * half));
        float scale = base * pop * slam(s);
        float jx = 0;
        float jy = 0;
        float tilt = 0;
        if (kind >= GALAXY) { // yalnızca titreme
            jx = Mth.sin(s * 71) * 3.5f;
            jy = Mth.cos(s * 89) * 3f;
            tilt = Mth.sin(s * 57) * 0.025f;
        }

        g.pose().pushMatrix();
        g.pose().translate(w / 2f + jx, 8 + tall * base + jy);
        g.pose().rotate(tilt);
        g.pose().scale(scale, scale);
        g.fill(-half, -tall, half, tall, 0xE8101018);

        if (kind >= FIREWORKS) {
            rainbowBorder(g, half, tall, s);
        } else {
            int color = COLORS[kind];
            g.fill(-half, -tall, half, -tall + 2, color);
            g.fill(-half, tall - 2, half, tall, color);
            g.fill(-half, -tall, -half + 2, tall, color);
            g.fill(half - 2, -tall, half, tall, color);
        }

        int x = -half + 8;
        if (kind >= GALAXY) { // harf harf gökkuşağı
            String plain = who.replaceAll("§.", "");
            int lx = x;
            for (int i = 0; i < plain.length(); i++) {
                String letter = "§l" + plain.charAt(i);
                g.drawString(font, letter, lx, -4, hsv((s * 0.6f + i * 0.06f) % 1f, 0.7f));
                lx += font.width(letter);
            }
        } else if (title == null) {
            g.drawString(font, who, x, -4, WHITE);
        } else {
            g.drawString(font, title, x + (textWidth - font.width(title)) / 2, -13, COLORS[kind]);
            g.drawString(font, who, x + (textWidth - font.width(who)) / 2, 3, WHITE);
        }
        if (kind == LAUGH) {
            int jump = (int) (Math.abs(Mth.sin(s * 8)) * -3);
            face(g, x + textWidth + 15, jump + 1, 11);
        }
        head(g, mc, half - head - 6, -head / 2, head);
        g.pose().popMatrix();
    }

    private void rainbowBorder(GuiGraphics g, int half, int tall, float s) {
        int thick = 3;
        for (int x = -half; x < half; x += 4) {
            int end = Math.min(half, x + 4);
            g.fill(x, -tall, end, -tall + thick, hsv(hue(x + half, s), 0.85f));
            g.fill(x, tall - thick, end, tall, hsv(hue(3 * half + 2 * tall - x, s), 0.85f));
        }
        for (int y = -tall + thick; y < tall - thick; y += 4) {
            int end = Math.min(tall - thick, y + 4);
            g.fill(half - thick, y, half, end, hsv(hue(2 * half + y + tall, s), 0.85f));
            g.fill(-half, y, -half + thick, end, hsv(hue(4 * half + 3 * tall - y, s), 0.85f));
        }
    }

    private static float hue(int distance, float s) {
        float value = distance / 180f - s * 0.8f;
        return value - (float) Math.floor(value);
    }

    /** Oyuncu listesindeki görünümden kafayı çizer; bulunamazsa soru işareti. */
    private void head(GuiGraphics g, Minecraft mc, int x, int y, int size) {
        findSender(mc);
        if (sender != null) {
            PlayerFaceRenderer.draw(g, sender.getSkin(), x, y, size);
        } else {
            g.fill(x, y, x + size, y + size, 0xFF4A4A55);
            g.drawCenteredString(mc.font, "?", x + size / 2, y + size / 2 - 4, WHITE);
        }
    }

    private void findSender(Minecraft mc) {
        if (sender == null && mc.getConnection() != null) sender = mc.getConnection().getPlayerInfo(current.name());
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
                number(config.limits[2]) + "+ → Jackpot", number(config.limits[3]) + "+ → Galaksi",
                number(config.halayLimit) + "+ → Halay"};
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

    /** step: aynı sesin tekrar çalmasını önler. 10k (teşekkür) kademesi bilerek sessizdir. */
    private void sounds(Minecraft mc, int kind, long age) {
        int next = 0;
        if (kind == JACKPOT) { // kaç makara durdu; 4 = kazandı
            float t = age / 1000f;
            next = t >= STOPS[2] + 0.3f ? 4 : t >= STOPS[2] ? 3 : t >= STOPS[1] ? 2 : t >= STOPS[0] ? 1 : 0;
        }
        if (next == step) return;
        step = next;
        switch (kind) {
            case LAUGH -> play(mc, LAUGH_SOUND, 1f);
            case THANKS -> { }
            case FIREWORKS -> play(mc, FIREWORK_SOUND, 1f);
            case JACKPOT -> {
                if (next == 0) play(mc, SPIN_SOUND, 1f);
                else if (next == 4) play(mc, WIN_SOUND, 1f);
                else play(mc, SoundEvents.ANVIL_PLACE, 1f); // DANK: Minecraft'ın örs koyma sesi
            }
            case GALAXY -> play(mc, GALAXY_SOUND, 1f);
            case HALAY -> play(mc, HALAY_SOUND, 1f);
            default -> play(mc, COIN_SOUND, 1f);
        }
    }

    private void play(Minecraft mc, SoundEvent sound, float pitch) {
        if (!config.sound) return;
        SimpleSoundInstance instance = SimpleSoundInstance.forUI(sound, pitch, Mth.clamp(config.volume, 0f, 1f));
        playing.add(instance);
        mc.getSoundManager().play(instance);
    }
}
