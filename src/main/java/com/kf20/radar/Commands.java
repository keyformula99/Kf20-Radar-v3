package com.kf20.radar;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;

/** Client-only commands. */
final class Commands {
    private abstract static class Local extends CommandBase {
        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) { return true; }

        @Override
        public int getRequiredPermissionLevel() { return 0; }
    }

    static final class Config extends Local {
        @Override
        public String getCommandName() { return "bwconfig"; }

        @Override
        public String getCommandUsage(ICommandSender sender) { return "/bwconfig [debug]"; }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            if (args.length == 1 && args[0].equalsIgnoreCase("debug")) {
                Radar.tracker.debug();
            } else {
                Radar.openRequested = true;
            }
        }
    }

    static final class Stats extends Local {
        @Override
        public String getCommandName() { return "stats"; }

        @Override
        public String getCommandUsage(ICommandSender sender) { return "/stats [username|scan]"; }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            if (args.length == 0) {
                Radar.tracker.printAll();
                return;
            }
            if (args[0].equalsIgnoreCase("scan")) {
                Radar.tracker.forceScan();
                return;
            }
            final String name = args[0];
            if (!Tracker.USERNAME.matcher(name).matches()) {
                Tracker.say("That is not a valid username.");
                return;
            }
            Tracker.say("Looking up " + name + "...");
            Radar.api.lookup(name, new PikaApi.Callback() {
                @Override
                public void done(final Result result) {
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        @Override
                        public void run() { Radar.tracker.printOne(name, result); }
                    });
                }
            });
        }
    }
}
