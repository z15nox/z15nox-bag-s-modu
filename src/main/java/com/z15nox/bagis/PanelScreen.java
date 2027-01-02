package com.z15nox.bagis;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Sol sütunda ayar paneli; animasyonlar ekranın ortasında görünür kalır. */
final class PanelScreen extends Screen {
    private final Config config;
    private final Overlay overlay;

    PanelScreen(Config config, Overlay overlay) {
        super(Component.literal("z15nox pay modu"));
        this.config = config;
        this.overlay = overlay;
    }

    @Override
    protected void init() {
        // Ekran kısaysa sığması için satır aralığı küçülür.
        int step = Math.max(17, Math.min(22, (height - 24) / 13));
        int y = 20;

        long[] amounts = {1_000, 31, config.limits[0], config.limits[1], config.limits[2], config.limits[3], config.halayLimit};
        for (long amount : amounts) {
            button(8, y, 130, "Test: " + String.format("%,d", amount), b -> {
                overlay.clear();
                overlay.add(new Parser.Donation(minecraft.getUser().getName(), amount));
            });
            y += step;
        }

        button(8, y, 130, soundText(), b -> {
            config.sound = !config.sound;
            config.save();
            b.setMessage(Component.literal(soundText()));
        });
        y += step;

        button(8, y, 130, volumeText(), b -> {
            int next = Math.round(config.volume * 4) + 1;
            config.volume = next > 4 ? 0.25f : next / 4f;
            config.save();
            b.setMessage(Component.literal(volumeText()));
        });
        y += step;

        button(8, y, 130, panelText(), b -> {
            config.panel = !config.panel;
            config.save();
            b.setMessage(Component.literal(panelText()));
        });
        y += step;

        // Fiyat listesinin yerini oklarla değiştir.
        button(8, y, 31, "←", b -> move(-10, 0));
        button(41, y, 31, "→", b -> move(10, 0));
        button(74, y, 31, "↑", b -> move(0, -10));
        button(107, y, 31, "↓", b -> move(0, 10));
        y += step;

        button(8, y, 130, "Sırayı temizle", b -> overlay.clear());
        y += step;
        button(8, y, 130, "Kapat", b -> onClose());
    }

    private void button(int x, int y, int w, String text, Button.OnPress action) {
        addRenderableWidget(Button.builder(Component.literal(text), action).bounds(x, y, w, 16).build());
    }

    private void move(int dx, int dy) {
        config.panel = true;
        config.panelX = Math.max(0, Math.min(width - 120, config.panelX + dx));
        config.panelY = Math.max(0, Math.min(height - 75, config.panelY + dy));
        config.save();
        rebuildWidgets();
    }

    private String soundText() {
        return "Ses: " + (config.sound ? "açık" : "kapalı");
    }

    private String volumeText() {
        return "Ses düzeyi: %" + Math.round(config.volume * 100);
    }

    private String panelText() {
        return "Fiyat listesi: " + (config.panel ? "açık" : "kapalı");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawString(font, title, 8, 7, 0xFFFFFFFF);
    }

    /** Bulanık arka plan yok, yoksa animasyon seçilemez. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
