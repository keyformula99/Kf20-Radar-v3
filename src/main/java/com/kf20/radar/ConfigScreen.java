package com.kf20.radar;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.io.IOException;
import java.util.Locale;

public class ConfigScreen extends GuiScreen {
    private final String[] labels = {"", "", "", "", "API key", "API address"};
    private final GuiTextField[] fields = new GuiTextField[6];
    private String message = "";
    private int left, top;

    @Override
    public void initGui() {
        buttonList.clear();
        left = width / 2 - 155;
        top = Math.max(18, height / 2 - 112);
        Settings s = Radar.settings;
        for (int id = 0; id < 14; id++) {
            int x = left + (id % 2) * 160;
            int y = top + (id / 2) * 21;
            buttonList.add(new GuiButton(id, x, y, 150, 20, label(id)));
        }
        String[] values = {String.valueOf(s.threshold), String.valueOf(s.medium), String.valueOf(s.high),
                String.valueOf(s.extreme), "", s.apiBase};
        for (int i = 0; i < fields.length; i++) {
            boolean small = i < 4;
            int x = small ? left + i * 79 : left + 70;
            int y = small ? top + 160 : top + 182 + (i - 4) * 18;
            fields[i] = new GuiTextField(i, fontRendererObj, x, y, small ? 72 : 240, 14);
            fields[i].setMaxStringLength(200);
            fields[i].setText(values[i]);
        }
        buttonList.add(new GuiButton(20, left, top + 218, 100, 20, "Copy Chat"));
        buttonList.add(new GuiButton(21, left + 105, top + 218, 100, 20, "Copy Alerts"));
        buttonList.add(new GuiButton(22, left + 210, top + 218, 100, 20, "Save & Close"));
    }

    private String label(int id) {
        Settings s = Radar.settings;
        switch (id) {
            case 0: return "Mod: " + onOff(s.enabled);
            case 1: return "Chat alerts: " + onOff(s.chatAlerts);
            case 2: return "Scan lobbies: " + onOff(s.scanLobby);
            case 3: return "Scan matches: " + onOff(s.scanMatch);
            case 4: return "HUD: " + onOff(s.hud);
            case 5: return "Show unverified: " + onOff(s.showUnverified);
            case 6: return "HUD background: " + onOff(s.hudBackground);
            case 7: return "Move HUD";
            case 8: return "HUD size: " + s.hudScale + "%";
            case 9: return "HUD rows: " + s.hudRows;
            case 10: return "Stats: " + s.interval;
            case 11: return "Mode: " + s.mode;
            case 12: return "Requests/min: " + s.perMinute;
            default: return "Clear player list";
        }
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    private static String next(String current, String... options) {
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(current)) return options[(i + 1) % options.length];
        }
        return options[0];
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        Settings s = Radar.settings;
        switch (button.id) {
            case 0: s.enabled = !s.enabled; break;
            case 1: s.chatAlerts = !s.chatAlerts; break;
            case 2: s.scanLobby = !s.scanLobby; break;
            case 3: s.scanMatch = !s.scanMatch; break;
            case 4: s.hud = !s.hud; break;
            case 5: s.showUnverified = !s.showUnverified; break;
            case 6: s.hudBackground = !s.hudBackground; break;
            case 7:
                if (apply()) mc.displayGuiScreen(new HudEditScreen());
                return;
            case 8: s.hudScale = s.hudScale >= 200 ? 50 : s.hudScale + 25; break;
            case 9: s.hudRows = s.hudRows >= 16 ? 2 : s.hudRows + 2; break;
            case 10: s.interval = next(s.interval, "total", "monthly", "weekly"); break;
            case 11: s.mode = next(s.mode, "ALL_MODES", "SOLO", "DOUBLES", "TRIPLES", "QUADS"); break;
            case 12: s.perMinute = s.perMinute >= 120 ? 30 : s.perMinute + 30; break;
            case 13: Radar.tracker.clear(); message = "Player list cleared"; return;
            case 20: copy(Radar.chatText(), "Chat"); return;
            case 21: copy(Radar.tracker.alertsText(), "Alerts"); return;
            case 22:
                if (apply()) mc.displayGuiScreen(null);
                return;
            default: return;
        }
        button.displayString = label(button.id);
    }

    private void copy(String text, String what) {
        if (text.isEmpty()) {
            message = "Nothing to copy yet";
        } else {
            setClipboardString(text);
            message = what + " copied to clipboard";
        }
    }

    /** Checks the text boxes and saves. An empty key box keeps the old key. */
    private boolean apply() {
        Settings s = Radar.settings;
        try {
            double[] v = new double[4];
            for (int i = 0; i < 4; i++) v[i] = Double.parseDouble(fields[i].getText().trim().replace(',', '.'));
            if (!(v[0] >= 0 && v[1] > 0 && v[1] < v[2] && v[2] < v[3])) throw new NumberFormatException();
            s.threshold = v[0];
            s.medium = v[1];
            s.high = v[2];
            s.extreme = v[3];
        } catch (NumberFormatException e) {
            message = "Medium, High and Extreme must be rising numbers";
            return false;
        }
        if (!fields[4].getText().trim().isEmpty()) s.apiKey = fields[4].getText().trim();
        s.apiBase = fields[5].getText().trim().toLowerCase(Locale.ROOT);
        s.save();
        Radar.api.reset();
        Radar.tracker.clear();
        return true;
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == 1) { // Esc: keep toggles, drop unsaved text boxes
            Radar.settings.save();
            mc.displayGuiScreen(null);
            return;
        }
        for (GuiTextField field : fields) field.textboxKeyTyped(character, key);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        super.mouseClicked(x, y, button);
        for (GuiTextField field : fields) field.mouseClicked(x, y, button);
    }

    @Override
    public void updateScreen() {
        for (GuiTextField field : fields) field.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "KF20 Radar Settings  " + message, width / 2, top - 13, 0x55FFFF);
        drawString(fontRendererObj, "FKDR:  alert above  |  medium  |  high  |  extreme", left, top + 149, 0xAAAAAA);
        for (int i = 4; i < 6; i++) {
            drawString(fontRendererObj, labels[i], left, top + 185 + (i - 4) * 18, 0xAAAAAA);
        }
        for (GuiTextField field : fields) field.drawTextBox();
        if (fields[4].getText().isEmpty()) {
            drawString(fontRendererObj, Radar.settings.apiKey.isEmpty() ? "paste key here" : "saved (hidden)",
                    left + 74, top + 185, 0x777777);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
