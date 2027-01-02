package com.z15nox.bagis;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/z15nox-bagis.json */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("z15nox-bagis.json");

    public boolean panel = true;
    public int panelX = 6;
    public int panelY = 40;
    public boolean sound = true;
    public float volume = 1.0f;
    /** Bu miktar ve üstünde halay + takla animasyonu oynar. */
    public long halayLimit = 20_000_000L;
    /** Alt sınırlar: orta, büyük, dev, efsane */
    public long[] limits = {10_000L, 100_000L, 1_000_000L, 10_000_000L};
    /** Sunucu farklı bir mesaj kullanırsa buraya regex eklenebilir (name ve amount gruplarıyla). */
    public List<String> ekPatterns = List.of();

    /** Yerleşik kalıplar dosyaya yazılmaz; böylece mod güncellenince onlar da güncellenir. */
    static final List<String> BUILT_IN = List.of(
            // AesirMC: "kojganda sana 10000$ gönderdi."
            "^(?:\\[[^\\]]{1,24}\\]\\s*|[^A-Za-z0-9_\\[<]{0,8})*(?<name>[A-Za-z0-9_]{1,16})\\s+sana\\s+\\$?\\s?(?<amount>\\d[\\d.,]*\\s?(?:[kmb](?![a-z]))?)\\s*(?:\\$|TL|TRY)?\\s*g[öo]nderdi\\W*$",
            "^(?:\\[[^\\]]{1,24}\\]\\s*|[^A-Za-z0-9_\\[<]{0,8})*(?<amount>\\d[\\d.,]*\\s?(?:[kmb](?![a-z]))?)[^A-Za-z0-9_]*(?:(?:TL|TRY)[^A-Za-z0-9_]+)?(?<name>[A-Za-z0-9_]{1,16})\\s+hesab[ıi]ndan\\s+al[ıi]nd[ıi]\\W*$",
            "^(?:\\[[^\\]]{1,24}\\]\\s*|[^A-Za-z0-9_\\[<]{0,8})*(?<name>[A-Za-z0-9_]{1,16}) paid you\\D{0,10}(?<amount>\\d[\\d.,]*\\s?[kmb]?)\\W*$"
    );

    List<String> allPatterns() {
        List<String> all = new ArrayList<>(BUILT_IN);
        all.addAll(ekPatterns);
        return all;
    }

    static Config load() {
        try {
            if (Files.isRegularFile(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Config.class);
                if (c != null) {
                    Config d = new Config();
                    if (c.limits == null || c.limits.length != 4) c.limits = d.limits;
                    if (c.ekPatterns == null) c.ekPatterns = d.ekPatterns;
                    return c;
                }
            } else {
                Config c = new Config();
                c.save();
                return c;
            }
        } catch (Exception e) {
            BagisMod.LOG.warn("Ayar dosyası okunamadı, varsayılanlar kullanılıyor", e);
        }
        return new Config();
    }

    void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Exception e) {
            BagisMod.LOG.warn("Ayar dosyası yazılamadı", e);
        }
    }
}
