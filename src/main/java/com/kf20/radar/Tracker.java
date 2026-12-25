package com.kf20.radar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** Finds players and remembers results for the current game. Game thread only. */
public final class Tracker {
    static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private static final class Entry {
        final String name;
        Result result; // null while loading
        boolean announced;
        Entry(String name) { this.name = name; }
    }

    private final Settings settings;
    private final PikaApi api;
    private final Map<String, Entry> players = new LinkedHashMap<String, Entry>();
    private Object world;
    private int ticks;
    private boolean warnedNoKey;
    String state = "not in BedWars";

    Tracker(Settings settings, PikaApi api) {
        this.settings = settings;
        this.api = api;
    }

    static void say(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(
                    EnumChatFormatting.AQUA + "[KF20 Radar] " + EnumChatFormatting.WHITE + text));
        }
    }

    void clear() {
        players.clear();
    }

    void tick() {
        if (++ticks % 20 != 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != world) {
            world = mc.theWorld;
            clear();
        }
        state = detect(mc);
        if (!settings.enabled || mc.thePlayer == null) return;
        boolean scan = (state.equals("lobby") && settings.scanLobby)
                || (state.equals("match") && settings.scanMatch);
        if (!scan) return;
        if (settings.apiKey.isEmpty()) {
            if (!warnedNoKey) say("No API key. Run /apikey, then paste it in /bwconfig.");
            warnedNoKey = true;
            return;
        }

        addPlayers(mc);
    }

    /** Usable names from the tab list, without yourself and server NPCs. */
    private static List<String> names(Minecraft mc) {
        List<String> names = new ArrayList<String>();
        for (NetworkPlayerInfo info : mc.thePlayer.sendQueue.getPlayerInfoMap()) {
            String name = info.getGameProfile().getName();
            UUID id = info.getGameProfile().getId();
            if (name == null || !USERNAME.matcher(name).matches()) continue;
            if (id != null && id.version() == 2) continue;
            if (!name.equalsIgnoreCase(mc.thePlayer.getName())) names.add(name);
        }
        return names;
    }

    private void addPlayers(Minecraft mc) {
        for (String name : names(mc)) {
            String key = name.toLowerCase(Locale.ROOT);
            if (players.size() >= 32) return; // protects your request limit
            if (!players.containsKey(key)) request(key, name);
        }
    }

    /** /stats scan: scans the tab list even if BedWars was not detected. */
    void forceScan() {
        Minecraft mc = Minecraft.getMinecraft();
        if (settings.apiKey.isEmpty()) {
            say("No API key. Run /apikey, then paste it in /bwconfig.");
            return;
        }
        List<String> names = names(mc);
        if (names.size() > 32) {
            say("Too many players (" + names.size() + "). This looks like a hub; join a game first.");
            return;
        }
        say("Scanning " + names.size() + " players...");
        players.clear();
        addPlayers(mc);
    }

    /** /bwconfig debug */
    void debug() {
        Minecraft mc = Minecraft.getMinecraft();
        ServerData server = mc.getCurrentServerData();
        say("State: " + detect(mc));
        say("Server: " + (server == null ? "none" : server.serverIP));
        List<String> names = names(mc);
        say("Tab entries: " + mc.thePlayer.sendQueue.getPlayerInfoMap().size() + ", usable names: " + names.size());
        say("First names: " + names.subList(0, Math.min(5, names.size())));
        for (String line : sidebar(mc)) say("Sidebar: " + line);
    }

    private void request(final String key, String name) {
        final Entry entry = new Entry(name);
        players.put(key, entry);
        api.lookup(name, new PikaApi.Callback() {
            @Override
            public void done(final Result result) {
                Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        if (players.get(key) != entry) return; // left that game
                        entry.result = result;
                        announce(entry);
                    }
                });
            }
        });
    }

    private void announce(Entry e) {
        if (e.announced || !settings.enabled || !settings.chatAlerts) return;
        e.announced = true;
        if (!e.result.verified) {
            if (settings.showUnverified) say(e.name + " | Unverified (" + e.result.reason + ")");
        } else if (e.result.fkdr() > settings.threshold) {
            say(color(e.result) + describe(e.name, e.result));
        }
    }

    private EnumChatFormatting color(Result r) {
        String level = r.level(settings);
        return level.equals("Extreme") ? EnumChatFormatting.DARK_RED
                : level.equals("High") ? EnumChatFormatting.RED
                : level.equals("Medium") ? EnumChatFormatting.YELLOW : EnumChatFormatting.GREEN;
    }

    private String describe(String name, Result r) {
        return name + " | FKDR: " + String.format(Locale.US, "%.2f", r.fkdr())
                + " | FK: " + r.finalKills + " | FD: " + r.finalDeaths
                + " | " + r.level(settings) + " Threat";
    }

    /** Verified players above the threshold, strongest first. */
    private List<Entry> threats() {
        List<Entry> list = new ArrayList<Entry>();
        for (Entry e : players.values()) {
            if (e.result != null && e.result.verified && e.result.fkdr() > settings.threshold) list.add(e);
        }
        Collections.sort(list, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) { return Double.compare(b.result.fkdr(), a.result.fkdr()); }
        });
        return list;
    }

    List<String> hudLines() {
        List<String> lines = new ArrayList<String>();
        for (Entry e : threats()) {
            if (lines.size() >= settings.hudRows) break;
            lines.add(color(e.result) + e.name + " " + String.format(Locale.US, "%.2f", e.result.fkdr())
                    + " " + e.result.level(settings));
        }
        if (!lines.isEmpty()) lines.add(0, EnumChatFormatting.AQUA + "KF20 Radar");
        return lines;
    }

    /** Clean text for the clipboard. Nothing is ever sent to the server. */
    String alertsText() {
        StringBuilder out = new StringBuilder();
        for (Entry e : threats()) {
            out.append("[KF20 Radar] ").append(e.name).append(" | FKDR: ")
                    .append(String.format(Locale.US, "%.2f", e.result.fkdr()))
                    .append(" | ").append(e.result.level(settings)).append(" Threat\n");
        }
        return out.toString();
    }

    /** /stats with no name. */
    void printAll() {
        say("State: " + state + ", players found: " + players.size());
        for (Entry e : players.values()) {
            printOne(e.name, e.result);
        }
    }

    void printOne(String name, Result r) {
        if (r == null) say(name + " | loading...");
        else if (r.verified) say(describe(name, r));
        else say(name + " | Unverified (" + r.reason + ")");
    }

    /** "lobby" (waiting), "match" or "not in BedWars". */
    private String detect(Minecraft mc) {
        if (mc.thePlayer == null) return "not in BedWars";
        ServerData server = mc.getCurrentServerData();
        List<String> lines = sidebar(mc);
        boolean bedwars = false;
        for (String line : lines) bedwars |= simplify(line).contains("bedwar");
        if (server == null || !server.serverIP.toLowerCase(Locale.ROOT).contains("pika")
                || !bedwars || names(mc).size() > 16) { // more names = hub
            return "not in BedWars";
        }
        for (int i = 1; i < lines.size(); i++) {
            String line = simplify(lines.get(i));
            if (line.contains("waiting") || line.contains("starting")) return "lobby";
        }
        return "match";
    }

    static List<String> sidebar(Minecraft mc) {
        List<String> lines = new ArrayList<String>();
        if (mc.theWorld == null) return lines;
        Scoreboard board = mc.theWorld.getScoreboard();
        ScoreObjective objective = board.getObjectiveInDisplaySlot(1);
        if (objective == null) return lines;
        lines.add(EnumChatFormatting.getTextWithoutFormattingCodes(objective.getDisplayName()));
        Collection<Score> scores = board.getSortedScores(objective);
        for (Score score : scores) {
            ScorePlayerTeam team = board.getPlayersTeam(score.getPlayerName());
            lines.add(EnumChatFormatting.getTextWithoutFormattingCodes(
                    ScorePlayerTeam.formatPlayerName(team, score.getPlayerName())));
        }
        return lines;
    }

    private static String simplify(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
