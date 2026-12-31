package com.z15nox.bagis;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Parser {
    record Donation(String name, long amount) {}

    private final List<Pattern> patterns = new ArrayList<>();

    Parser(List<String> sources) {
        for (String source : sources) {
            try {
                patterns.add(Pattern.compile(source, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
            } catch (Exception e) {
                BagisMod.LOG.warn("Hatalı regex atlandı: {}", source);
            }
        }
    }

    Donation parse(String message) {
        if (message == null || message.length() > 256) return null;
        String text = message.replaceAll("§.", "").replaceAll("[\\u200B-\\u200F\\uFEFF]", "").strip();
        for (Pattern pattern : patterns) {
            Matcher m = pattern.matcher(text);
            if (!m.find()) continue;
            long amount = amount(m.group("amount"));
            if (amount > 0) return new Donation(m.group("name"), amount);
        }
        return null;
    }

    /** 2500, 2.500, 2,5k, 1.5m, 1b gibi yazımları çözer. Geçersizse -1. */
    static long amount(String raw) {
        try {
            String s = raw.toLowerCase(Locale.ROOT).replaceAll("\\s", "");
            long factor = 1;
            if (s.endsWith("k")) factor = 1_000L;
            else if (s.endsWith("m")) factor = 1_000_000L;
            else if (s.endsWith("b")) factor = 1_000_000_000L;
            if (factor > 1) s = s.substring(0, s.length() - 1);
            if (s.matches("\\d{1,3}([.,]\\d{3})+")) s = s.replaceAll("[.,]", "");
            else s = s.replace(',', '.');
            return new BigDecimal(s).multiply(BigDecimal.valueOf(factor)).longValueExact();
        } catch (Exception e) {
            return -1;
        }
    }
}
