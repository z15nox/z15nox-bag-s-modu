package com.z15nox.bagis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.Random;

/** Sıradaki bağışları tek tek oynatır. Tüm çizimler düz dikdörtgen ve yazıdır. */
final class Overlay {
    private static final String[] TITLES = {"Bağış", "Güzel bağış", "Büyük bağış", "Dev bağış", "EFSANE BAĞIŞ"};
    private static final int[] COLORS = {0xFF7CE0A0, 0xFF5CC8FF, 0xFFB98CFF, 0xFFFFB347, 0xFFFF5C7A};

    private final Config config;
    private final ArrayDeque<Parser.Donation> queue = new ArrayDeque<>();
    private Parser.Donation current;
    private long started;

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

    private int tier(long amount) {
        int tier = 0;
        for (long limit : config.limits) if (amount >= limit) tier++;
        return tier;
    }

    void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        if (config.panel) panel(g, mc);

        long now = System.currentTimeMillis();
        if (current == null) {
            current = queue.poll();
            if (current == null) return;
            started = now;
            play(mc, tier(current.amount()));
        }

        int tier = tier(current.amount());
        long duration = 3000L + tier * 1500L;
        long age = now - started;
        if (age >= duration) {
            current = null;
            return;
        }

        int w = g.guiWidth();
        int h = g.guiHeight();
        int color = COLORS[tier];
        float seconds = age / 1000f;
        // Açılışta büyüyerek gelir, kapanışta küçülür.
        float t = Math.min(1f, Math.min(age / 350f, (duration - age) / 350f));
        float pop = 1f - (1f - t) * (1f - t);

        // 1: coin yağmuru, 2: havai fişek, 3: şok dalgası, 4: hepsi + ışınlar
        if (tier == 1) coins(g, seconds, w, h, 40);
        if (tier == 2) fireworks(g, seconds, w, h, 4);
        if (tier == 3) {
            flash(g, age, w, h, color);
            shockwaves(g, seconds, w / 2, h / 3, color);
            coins(g, seconds, w, h, 90);
        }
        if (tier == 4) {
            flash(g, age, w, h, color);
            rays(g, seconds, w / 2, h / 3, w, pop);
            fireworks(g, seconds, w, h, 8);
            coins(g, seconds, w, h, 160);
            frame(g, seconds, w, h);
        }

        String line = current.name() + "  •  " + String.format("%,d", current.amount());
        int cardW = Math.max(180, mc.font.width(line) + 40);
        float scale = pop * (1f + tier * 0.2f);
        if (tier == 4) scale *= 1f + 0.05f * (float) Math.sin(seconds * 8);
        // Dev bağışlarda ilk saniye kart sarsılır.
        float shake = tier >= 3 && seconds < 1f ? (float) Math.sin(seconds * 60) * 6 * (1f - seconds) : 0;

        g.pose().pushMatrix();
        g.pose().translate(w / 2f + shake, tier >= 3 ? h / 3f : 20 + 24 * scale);
        g.pose().scale(scale, scale);
        int x = -cardW / 2;
        int titleColor = tier == 4 ? rainbow(seconds) : color;
        g.fill(x, -20, x + cardW, 20, 0xE0101018);
        g.fill(x, -20, x + cardW, -18, titleColor);
        g.fill(x, 18, x + (int) (cardW * (1f - (float) age / duration)), 20, titleColor);
        g.drawCenteredString(mc.font, TITLES[tier], 0, -11, titleColor);
        g.drawCenteredString(mc.font, line, 0, 3, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    private static int rainbow(float seconds) {
        return 0xFF000000 | Mth.hsvToRgb(seconds * 0.6f % 1f, 0.7f, 1f);
    }

    private void coins(GuiGraphics g, float seconds, int w, int h, int count) {
        Random random = new Random(started);
        for (int i = 0; i < count; i++) {
            int x = random.nextInt(Math.max(1, w));
            float speed = 70 + random.nextFloat() * 90;
            float delay = random.nextFloat() * 2f;
            if (seconds < delay) continue;
            int y = (int) ((seconds - delay) * speed) - 8;
            if (y > h) continue;
            // Genişlik değiştikçe para dönüyormuş gibi görünür.
            int half = 1 + (int) (Math.abs(Math.sin(seconds * 6 + i)) * 2);
            g.fill(x - half, y - 3, x + half, y + 3, 0xFFB8860B);
            g.fill(x - half + 1, y - 2, x + half - 1, y + 2, 0xFFFFD84A);
        }
    }

    private void fireworks(GuiGraphics g, float seconds, int w, int h, int count) {
        Random random = new Random(started + 1);
        for (int i = 0; i < count; i++) {
            int cx = (int) (w * (0.1f + random.nextFloat() * 0.8f));
            int cy = (int) (h * (0.15f + random.nextFloat() * 0.5f));
            int color = 0xFF000000 | Mth.hsvToRgb(random.nextFloat(), 0.65f, 1f);
            float local = seconds - i * 0.45f;
            if (local < 0 || local > 1.3f) continue;
            float radius = 70 * (1f - (1f - local / 1.3f) * (1f - local / 1.3f));
            for (int p = 0; p < 24; p++) {
                double angle = p * Math.PI / 12;
                int x = (int) (cx + Math.cos(angle) * radius);
                int y = (int) (cy + Math.sin(angle) * radius + local * local * 25);
                g.fill(x, y, x + 3, y + 3, color);
            }
        }
    }

    private void shockwaves(GuiGraphics g, float seconds, int cx, int cy, int color) {
        for (int ring = 0; ring < 3; ring++) {
            float local = seconds - ring * 0.35f;
            if (local < 0 || local > 1.5f) continue;
            float radius = 20 + local * 220;
            for (int p = 0; p < 90; p++) {
                double angle = p * Math.PI / 45;
                int x = (int) (cx + Math.cos(angle) * radius);
                int y = (int) (cy + Math.sin(angle) * radius);
                g.fill(x, y, x + 4, y + 4, color);
            }
        }
    }

    private void rays(GuiGraphics g, float seconds, int cx, int cy, int length, float pop) {
        for (int i = 0; i < 16; i++) {
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().rotate((float) (i * Math.PI / 8) + seconds * 0.5f);
            g.fill(30, -5, (int) (length * pop), 5, (rainbow(seconds + i * 0.1f) & 0x00FFFFFF) | 0x38000000);
            g.pose().popMatrix();
        }
    }

    /** Tek seferlik, yavaşça sönen renk parlaması. */
    private void flash(GuiGraphics g, long age, int w, int h, int color) {
        if (age >= 600) return;
        int alpha = (int) (110 * (1f - age / 600f));
        g.fill(0, 0, w, h, (color & 0x00FFFFFF) | (alpha << 24));
    }

    private void frame(GuiGraphics g, float seconds, int w, int h) {
        int color = rainbow(seconds);
        g.fill(0, 0, w, 4, color);
        g.fill(0, h - 4, w, h, color);
        g.fill(0, 4, 4, h - 4, color);
        g.fill(w - 4, 4, w, h - 4, color);
    }

    private void panel(GuiGraphics g, Minecraft mc) {
        int x = config.panelX;
        int y = config.panelY;
        g.fill(x, y, x + 110, y + 18 + TITLES.length * 11, 0x90000000);
        g.drawString(mc.font, "z15nox bağış", x + 6, y + 5, 0xFFFFFFFF);
        for (int i = 0; i < TITLES.length; i++) {
            String price = i == 0 ? "1+" : shortNumber(config.limits[i - 1]) + "+";
            g.drawString(mc.font, price, x + 6, y + 18 + i * 11, COLORS[i]);
        }
        if (!queue.isEmpty()) g.drawString(mc.font, "Sırada: " + queue.size(), x + 55, y + 18, 0xFFCCCCCC);
    }

    private static String shortNumber(long n) {
        if (n >= 1_000_000 && n % 1_000_000 == 0) return n / 1_000_000 + "m";
        if (n >= 1_000 && n % 1_000 == 0) return n / 1_000 + "k";
        return Long.toString(n);
    }

    private void play(Minecraft mc, int tier) {
        if (!config.sound) return;
        SoundEvent sound = switch (tier) {
            case 0 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case 1, 2 -> SoundEvents.PLAYER_LEVELUP;
            case 3 -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST;
            default -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
        };
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f, Math.max(0f, Math.min(1f, config.volume))));
    }
}
