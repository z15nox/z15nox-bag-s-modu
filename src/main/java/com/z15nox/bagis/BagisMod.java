package com.z15nox.bagis;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class BagisMod implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("z15nox_bagis");

    private Config config;
    private Parser parser;
    private Overlay overlay;
    private boolean renderFailed;

    @Override
    public void onInitializeClient() {
        reload();

        // Ayarlar > Kontroller ekranından değiştirilebilir. Varsayılan: K
        KeyMapping panelKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.z15nox_bagis.panel", GLFW.GLFW_KEY_K,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("z15nox_bagis", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (panelKey.consumeClick()) client.setScreen(new PanelScreen(config, overlay));
        });

        // Yalnızca sistem mesajları: oyuncular sohbete yazarak sahte bağış tetikleyemesin.
        ClientReceiveMessageEvents.GAME.register((message, actionBar) -> {
            if (actionBar) return;
            try {
                Parser.Donation donation = parser.parse(message.getString());
                if (donation != null) overlay.add(donation);
            } catch (Exception e) {
                LOG.warn("Mesaj işlenemedi", e);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> overlay.clear());

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("z15nox_bagis", "overlay"), (graphics, delta) -> {
            try {
                overlay.render(graphics);
            } catch (Exception e) {
                // Çizim hatası oyunu çökertmesin; sıra temizlenir ve bir kez loglanır.
                overlay.clear();
                if (!renderFailed) LOG.error("Çizim hatası", e);
                renderFailed = true;
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("z15")
                .then(literal("test").then(argument("miktar", StringArgumentType.word()).executes(context -> {
                    long amount = Parser.amount(StringArgumentType.getString(context, "miktar"));
                    if (amount <= 0) {
                        context.getSource().sendError(Component.literal("Örnek: /z15 test 1m"));
                        return 0;
                    }
                    overlay.add(new Parser.Donation(context.getSource().getClient().getUser().getName(), amount));
                    return 1;
                })))
                .then(literal("temizle").executes(context -> {
                    overlay.clear();
                    return 1;
                }))
                .then(literal("panel").executes(context -> {
                    config.panel = !config.panel;
                    config.save();
                    return 1;
                }).then(argument("x", IntegerArgumentType.integer(0))
                        .then(argument("y", IntegerArgumentType.integer(0)).executes(context -> {
                            config.panelX = IntegerArgumentType.getInteger(context, "x");
                            config.panelY = IntegerArgumentType.getInteger(context, "y");
                            config.panel = true;
                            config.save();
                            return 1;
                        }))))
                .then(literal("ses").executes(context -> {
                    config.sound = !config.sound;
                    config.save();
                    context.getSource().sendFeedback(Component.literal("Ses: " + (config.sound ? "açık" : "kapalı")));
                    return 1;
                }))
                .then(literal("yenile").executes(context -> {
                    reload();
                    context.getSource().sendFeedback(Component.literal("Ayarlar yenilendi."));
                    return 1;
                }))));
    }

    private void reload() {
        config = Config.load();
        parser = new Parser(config.allPatterns());
        overlay = new Overlay(config);
        renderFailed = false;
    }
}
