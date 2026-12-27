package com.karl.playertagger.command;

import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.gui.GuiAddPlayerStep1;
import com.karl.playertagger.gui.GuiTagList;
import com.karl.playertagger.gui.GuiUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ChatComponentText;

public class TagCommand {
    private static final List<String> COMMAND_NAMES = Arrays.asList("tag", "playertag", "sweatradar", "ptag");
    private static final String[] SUBCOMMANDS = new String[]{"menu", "add", "remove", "sync", "config"};

    public boolean tryExecute(String rawMessage) {
        if (rawMessage == null) {
            return false;
        }
        String trimmed = rawMessage.trim();
        if (!trimmed.startsWith("/")) {
            return false;
        }
        String withoutSlash = trimmed.substring(1).trim();
        if (withoutSlash.isEmpty()) {
            return false;
        }
        String[] parts = withoutSlash.split("\\s+");
        String cmd = parts[0].toLowerCase();
        if (!COMMAND_NAMES.contains(cmd)) {
            return false;
        }
        String[] args = parts.length > 1 ? Arrays.copyOfRange(parts, 1, parts.length) : new String[0];
        this.execute(args);
        return true;
    }

    public void execute(String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("menu") || args[0].equalsIgnoreCase("list")) {
            GuiUtils.displayScreen(new GuiTagList(null));
            return;
        }
        if (args[0].equalsIgnoreCase("add")) {
            String prefill = args.length > 1 ? args[1] : "";
            GuiUtils.displayScreen(new GuiAddPlayerStep1(null, prefill));
            return;
        }
        if (args[0].equalsIgnoreCase("remove") || args[0].equalsIgnoreCase("del")) {
            if (args.length < 2) {
                send("\u00a7cVerwendung: /tag remove <Spielername>");
                return;
            }
            String name = args[1];
            boolean removed = TagManager.getInstance().removePlayer(name);
            if (removed) {
                send("\u00a7a[PlayerTagger] Spieler '\u00a7e" + name + "\u00a7a' erfolgreich aus der Liste entfernt!");
            } else {
                send("\u00a7c[PlayerTagger] Spieler '\u00a7e" + name + "\u00a7c' wurde nicht gefunden.");
            }
            return;
        }
        if (args[0].equalsIgnoreCase("sync") || args[0].equalsIgnoreCase("firebase")) {
            send("\u00a7e[PlayerTagger] Synchronisiere mit Google Firebase...");
            TagManager.getInstance().syncFromFirebase(true);
            return;
        }
        if (args[0].equalsIgnoreCase("config") || args[0].equalsIgnoreCase("settings") || args[0].equalsIgnoreCase("oneconfig")) {
            PlayerTaggerConfig.openConfigScreen(null);
            return;
        }
        send("\u00a76--- PlayerTagger Befehle ---");
        send("\u00a7e/tag \u00a77- \u00d6ffnet die Spieler-Liste");
        send("\u00a7e/tag add [Name] \u00a77- Startet den Assistenten");
        send("\u00a7e/tag remove <Name> \u00a77- L\u00f6scht einen Spieler");
        send("\u00a7e/tag sync \u00a77- Synchronisiert die Shared-Liste");
        send("\u00a7e/tag config \u00a77- \u00d6ffnet Config");
    }

    public List<String> getTabCompletions(String fullInput) {
        if (fullInput == null || !fullInput.startsWith("/")) {
            return null;
        }
        String withoutSlash = fullInput.substring(1);
        String[] parts = withoutSlash.split(" ", -1);
        if (parts.length == 0) {
            return null;
        }
        if (parts.length == 1) {
            String prefix = parts[0].toLowerCase();
            List<String> out = new ArrayList<String>();
            for (String alias : COMMAND_NAMES) {
                if (alias.startsWith(prefix)) {
                    out.add("/" + alias);
                }
            }
            return out.isEmpty() ? null : out;
        }
        String cmd = parts[0].toLowerCase();
        if (!COMMAND_NAMES.contains(cmd)) {
            return null;
        }
        if (parts.length == 2) {
            String prefix = parts[1].toLowerCase();
            List<String> out = new ArrayList<String>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix)) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (parts.length == 3 && (parts[1].equalsIgnoreCase("add") || parts[1].equalsIgnoreCase("remove") || parts[1].equalsIgnoreCase("del"))) {
            String prefix = parts[2].toLowerCase();
            List<String> out = new ArrayList<String>();
            try {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.getNetHandler() != null && mc.getNetHandler().getPlayerInfoMap() != null) {
                    for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                        if (info.getGameProfile() == null || info.getGameProfile().getName() == null) continue;
                        String n = info.getGameProfile().getName();
                        if (n.toLowerCase().startsWith(prefix)) {
                            out.add(n);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            return out;
        }
        return new ArrayList<String>();
    }

    private static void send(String msg) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(msg));
        }
    }
}
