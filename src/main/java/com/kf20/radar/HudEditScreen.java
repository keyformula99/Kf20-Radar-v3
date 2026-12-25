package com.kf20.radar;

import net.minecraft.client.gui.GuiScreen;

import java.io.IOException;
import java.util.Arrays;

/** Click or drag to place the HUD. Esc saves and returns. */
public class HudEditScreen extends GuiScreen {
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Click or drag to move the HUD. Press Esc when done.",
                width / 2, height / 2, 0xFFFFFF);
        Hud.draw(Arrays.asList("KF20 Radar", "Example 5.42 High"), Radar.settings.hudX, Radar.settings.hudY);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        move(x, y);
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        move(x, y);
    }

    private void move(int x, int y) {
        Radar.settings.hudX = x;
        Radar.settings.hudY = y;
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == 1) { // Esc
            Radar.settings.save();
            mc.displayGuiScreen(new ConfigScreen());
        }
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
