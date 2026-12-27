package com.karl.playertagger.render;

import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.data.TaggedPlayer;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

public class TabListHandler {
    private static final Set<String> modifiedPlayerNames = new HashSet<String>();
    private static final Map<String, IChatComponent> originalDisplayNames = new HashMap<String, IChatComponent>();

    public void onWorldUnload() {
        originalDisplayNames.clear();
        modifiedPlayerNames.clear();
    }

    public void onClientTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null || mc.getNetHandler() == null) {
            return;
        }
        boolean active = PlayerTaggerConfig.enabled && PlayerTaggerConfig.tabListTagging;
        TagManager tagManager = TagManager.getInstance();
        if (!active || !tagManager.hasAnyTags()) {
            if (!modifiedPlayerNames.isEmpty()) {
                TabListHandler.resetAllModifiedNames();
            }
            return;
        }
        if (mc.theWorld.getTotalWorldTime() % 5L == 0L) {
            this.updateTabDisplayNames(tagManager);
        }
    }

    private void updateTabDisplayNames(TagManager tagManager) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.getNetHandler() == null) {
                return;
            }
            Collection<NetworkPlayerInfo> playerInfoMap = mc.getNetHandler().getPlayerInfoMap();
            if (playerInfoMap == null || playerInfoMap.isEmpty()) {
                return;
            }
            NetworkPlayerInfo[] infoArray;
            synchronized (playerInfoMap) {
                infoArray = playerInfoMap.toArray(new NetworkPlayerInfo[0]);
            }
            for (NetworkPlayerInfo info : infoArray) {
                String realName;
                if (info == null || info.getGameProfile() == null || (realName = info.getGameProfile().getName()) == null) continue;
                String lowerName = realName.toLowerCase();
                TaggedPlayer tag = tagManager.getTaggedPlayer(realName);
                if (tag != null) {
                    IChatComponent origComp = originalDisplayNames.get(lowerName);
                    IChatComponent currentComp = info.getDisplayName();
                    if (currentComp != null) {
                        String currentFormatted = currentComp.getFormattedText();
                        boolean isModifiedByUs = currentFormatted.contains(tag.getColorCode())
                                || (!tag.getIcon().isEmpty() && currentFormatted.contains(tag.getIcon()))
                                || (!tag.getGameMode().isEmpty() && currentFormatted.contains(tag.getGameMode()))
                                || (!tag.getCustomInfo().isEmpty() && currentFormatted.contains(tag.getCustomInfo()));
                        if (!isModifiedByUs) {
                            origComp = currentComp;
                            originalDisplayNames.put(lowerName, origComp);
                        }
                    }
                    String origFormatted = origComp != null ? origComp.getFormattedText() : null;
                    String prefix = "";
                    String suffix = "";
                    if (origFormatted != null && !origFormatted.isEmpty()) {
                        int nameIndex2 = origFormatted.toLowerCase().indexOf(realName.toLowerCase());
                        if (nameIndex2 != -1) {
                            prefix = origFormatted.substring(0, nameIndex2);
                            suffix = origFormatted.substring(nameIndex2 + realName.length());
                        }
                    } else if (info.getPlayerTeam() != null) {
                        String formattedTeam = ScorePlayerTeam.formatPlayerName(info.getPlayerTeam(), realName);
                        int nameIndex = formattedTeam.toLowerCase().indexOf(realName.toLowerCase());
                        if (nameIndex != -1) {
                            prefix = formattedTeam.substring(0, nameIndex);
                            suffix = formattedTeam.substring(nameIndex + realName.length());
                        }
                    }
                    StringBuilder formatted = new StringBuilder(64);
                    formatted.append(prefix);
                    formatted.append(tag.getColorCode());
                    if (!tag.getIcon().isEmpty()) {
                        formatted.append("[").append(tag.getIcon()).append("] ");
                    }
                    formatted.append(tag.getColorCode()).append(realName).append("\u00a7r");
                    formatted.append(suffix);
                    StringBuilder subInfo = new StringBuilder(32);
                    if (!tag.getGameMode().isEmpty()) {
                        subInfo.append(tag.getGameMode());
                    }
                    if (!tag.getCustomInfo().isEmpty()) {
                        if (subInfo.length() > 0) {
                            subInfo.append(" \u2022 ");
                        }
                        subInfo.append(tag.getCustomInfo());
                    }
                    if (subInfo.length() > 0) {
                        formatted.append(" \u00a77[").append(tag.getColorCode()).append((CharSequence) subInfo).append("\u00a77]\u00a7r");
                    }
                    String formattedStr = formatted.toString();
                    if (info.getDisplayName() != null && formattedStr.equals(info.getDisplayName().getFormattedText())) continue;
                    info.setDisplayName(new ChatComponentText(formattedStr));
                    modifiedPlayerNames.add(lowerName);
                    continue;
                }
                if (!modifiedPlayerNames.contains(lowerName)) continue;
                IChatComponent original = originalDisplayNames.remove(lowerName);
                info.setDisplayName(original);
                modifiedPlayerNames.remove(lowerName);
            }
        } catch (Exception ignored) {
        }
    }

    public static void resetPlayer(String username) {
        if (username == null) {
            return;
        }
        try {
            String lower = username.toLowerCase();
            modifiedPlayerNames.remove(lower);
            IChatComponent original = originalDisplayNames.remove(lower);
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.getNetHandler() == null) {
                return;
            }
            Collection<NetworkPlayerInfo> playerInfoMap = mc.getNetHandler().getPlayerInfoMap();
            if (playerInfoMap != null) {
                for (NetworkPlayerInfo info : playerInfoMap) {
                    if (info == null || info.getGameProfile() == null || info.getGameProfile().getName() == null
                            || !info.getGameProfile().getName().equalsIgnoreCase(username)) continue;
                    info.setDisplayName(original);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void resetAllModifiedNames() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.getNetHandler() == null) {
                return;
            }
            Collection<NetworkPlayerInfo> playerInfoMap = mc.getNetHandler().getPlayerInfoMap();
            if (playerInfoMap != null) {
                for (NetworkPlayerInfo info : playerInfoMap) {
                    String lower;
                    if (info == null || info.getGameProfile() == null || info.getGameProfile().getName() == null
                            || !modifiedPlayerNames.contains(lower = info.getGameProfile().getName().toLowerCase())) continue;
                    IChatComponent original = originalDisplayNames.remove(lower);
                    info.setDisplayName(original);
                }
            }
            modifiedPlayerNames.clear();
            originalDisplayNames.clear();
        } catch (Exception ignored) {
        }
    }
}
