package com.kf20.radar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.LinkedList;

@Mod(modid = "kf20radar", name = "KF20 Radar", version = "1.0.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class Radar {
    private static final int CHAT_LIMIT = 100;

    public static Settings settings;
    public static PikaApi api;
    public static Tracker tracker;

    /** Set by /bwconfig: the GUI opens on the next tick, after the chat screen has closed. */
    static boolean openRequested;

    private final LinkedList<String> chat = new LinkedList<String>();
    private static Radar instance;
    private final KeyBinding openKey = new KeyBinding("Open KF20 Radar", Keyboard.KEY_RSHIFT, "KF20 Radar");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        instance = this;
        settings = new Settings(event.getSuggestedConfigurationFile());
        api = new PikaApi(settings, event.getModLog());
        tracker = new Tracker(settings, api);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(openKey);
        MinecraftForge.EVENT_BUS.register(this);
        ClientCommandHandler.instance.registerCommand(new Commands.Config());
        ClientCommandHandler.instance.registerCommand(new Commands.Stats());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (openRequested) {
            openRequested = false;
            Minecraft.getMinecraft().displayGuiScreen(new ConfigScreen());
        }
        tracker.tick();
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (openKey.isPressed()) Minecraft.getMinecraft().displayGuiScreen(new ConfigScreen());
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.type == 2) return; // action bar text, not chat
        chat.add(EnumChatFormatting.getTextWithoutFormattingCodes(event.message.getUnformattedText()));
        while (chat.size() > CHAT_LIMIT) chat.removeFirst();
    }

    @SubscribeEvent
    public void onRender(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT) return;
        if (settings.enabled && settings.hud && !(Minecraft.getMinecraft().currentScreen instanceof HudEditScreen)) {
            Hud.draw(tracker.hudLines(), settings.hudX, settings.hudY);
        }
    }

    /** Recent chat, one message per line. */
    static String chatText() {
        StringBuilder out = new StringBuilder();
        for (String line : instance.chat) out.append(line).append('\n');
        return out.toString();
    }
}
