package com.kf20.radar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;

import java.util.List;

final class Hud {
    static void draw(List<String> lines, int x, int y) {
        if (lines.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        float scale = Radar.settings.hudScale / 100.0F;
        int width = 0;
        for (String line : lines) width = Math.max(width, mc.fontRendererObj.getStringWidth(line));

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        if (Radar.settings.hudBackground) Gui.drawRect(-2, -2, width + 2, lines.size() * 10, 0x90000000);
        for (int i = 0; i < lines.size(); i++) {
            mc.fontRendererObj.drawStringWithShadow(lines.get(i), 0.0F, i * 10.0F, 0xFFFFFF);
        }
        GlStateManager.popMatrix();
    }
}
