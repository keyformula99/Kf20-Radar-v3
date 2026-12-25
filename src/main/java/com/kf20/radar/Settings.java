package com.kf20.radar;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/** Saved in .minecraft/config/kf20radar.cfg */
public final class Settings {
    private final Configuration file;

    // volatile: some are read by the lookup threads
    public volatile boolean enabled, scanLobby, scanMatch, chatAlerts, hud, hudBackground, showUnverified;
    public volatile int hudX, hudY, hudScale, hudRows, perMinute;
    public volatile double threshold, medium, high, extreme;
    public volatile String apiKey, apiBase, interval, mode;

    public Settings(File path) {
        file = new Configuration(path);
        load();
    }

    public void load() {
        file.load();
        enabled = bool("enabled", true);
        scanLobby = bool("scanLobby", true);
        scanMatch = bool("scanMatch", true);
        chatAlerts = bool("chatAlerts", true);
        hud = bool("hud", true);
        hudBackground = bool("hudBackground", true);
        showUnverified = bool("showUnverified", true);
        hudX = integer("hudX", 4);
        hudY = integer("hudY", 4);
        hudScale = clamp(integer("hudScale", 100), 50, 200);
        hudRows = clamp(integer("hudRows", 8), 1, 16);
        perMinute = clamp(integer("requestsPerMinute", 60), 10, 120);
        threshold = number("alertAboveFkdr", 1.0);
        medium = number("mediumFkdr", 2.0);
        high = number("highFkdr", 5.0);
        extreme = number("extremeFkdr", 10.0);
        apiKey = string("apiKey", "");
        apiBase = string("apiBase", "https://stats.pika-network.net/api");
        interval = string("interval", "total");
        mode = string("mode", "ALL_MODES");
        file.save();
    }

    /** Writes the current values to disk. */
    public void save() {
        put("enabled", enabled);
        put("scanLobby", scanLobby);
        put("scanMatch", scanMatch);
        put("chatAlerts", chatAlerts);
        put("hud", hud);
        put("hudBackground", hudBackground);
        put("showUnverified", showUnverified);
        put("hudX", hudX);
        put("hudY", hudY);
        put("hudScale", hudScale);
        put("hudRows", hudRows);
        put("requestsPerMinute", perMinute);
        put("alertAboveFkdr", threshold);
        put("mediumFkdr", medium);
        put("highFkdr", high);
        put("extremeFkdr", extreme);
        put("apiKey", apiKey);
        put("apiBase", apiBase);
        put("interval", interval);
        put("mode", mode);
        file.save();
    }

    private void put(String key, Object value) {
        file.getCategory(Configuration.CATEGORY_GENERAL).get(key).set(String.valueOf(value));
    }

    private String string(String key, String fallback) {
        return file.get(Configuration.CATEGORY_GENERAL, key, fallback).getString().trim();
    }

    private boolean bool(String key, boolean fallback) {
        return file.get(Configuration.CATEGORY_GENERAL, key, fallback).getBoolean(fallback);
    }

    private int integer(String key, int fallback) {
        return file.get(Configuration.CATEGORY_GENERAL, key, fallback).getInt(fallback);
    }

    private double number(String key, double fallback) {
        return file.get(Configuration.CATEGORY_GENERAL, key, fallback).getDouble(fallback);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
