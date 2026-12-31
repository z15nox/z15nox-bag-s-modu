package com.z15nox.bagis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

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
        long duration = 3000L + tier * 1000L;
        long age = now - started;
        if (age >= duration) {
            current = null;
            return;
        }

        int w = g.guiWidth();
        int h = g.guiHeight();
        int color = COLORS[tier];
        particles(g, tier, age, w, h, color);

        // Kart yukarıdan kayarak girer, sonunda geri çıkar.
        float in = Math.min(1f, age / 350f);
        float out = Math.min(1f, (duration - age) / 350f);
        float t = Math.min(in, out);
        float eased = 1f - (1f - t) * (1f - t);

        String title = TITLES[tier];
        String line = current.name() + "  •  " + String.format("%,d", current.amount());
        int cardW = Math.max(180, mc.font.width(line) + 40);
        int x = (w - cardW) / 2;
        int y = (int) (-50 + eased * 68);

        g.fill(x, y, x + cardW, y + 40, 0xE0101018);
        g.fill(x, y, x + cardW, y + 2, color);
        int left = (int) (cardW * (1f - (float) age / duration));
        g.fill(x, y + 38, x + left, y + 40, color);
        g.drawCenteredString(mc.font, title, w / 2, y + 9, color);
        g.drawCenteredString(mc.font, line, w / 2, y + 23, 0xFFFFFFFF);
    }

    private void particles(GuiGraphics g, int tier, long age, int w, int h, int color) {
        if (tier == 0) return;
        Random random = new Random(started);
        float seconds = age / 1000f;
        for (int i = 0; i < tier * 45; i++) {
            float startX = random.nextFloat() * w;
            float speed = 40 + random.nextFloat() * 90;
            float delay = random.nextFloat() * 1.5f;
            if (seconds < delay) continue;
            int px = (int) (startX + Math.sin(seconds * 3 + i) * 8);
            int py = (int) ((seconds - delay) * speed) - 4;
            if (py > h) continue;
            int size = 2 + i % 3;
            g.fill(px, py, px + size, py + size, i % 3 == 0 ? 0xFFFFFFFF : color);
        }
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
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f, 1.0f));
    }
}
