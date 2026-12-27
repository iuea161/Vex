package com.karl.playertagger.render;

import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.data.TaggedPlayer;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;

public class AlertManager {
    private final Set<String> alertedPlayers = new HashSet<String>();
    private String activeAlertMessage = null;
    private long alertExpireTime = 0L;
    private int checkCooldown = 0;

    public void onWorldUnload() {
        this.alertedPlayers.clear();
        this.activeAlertMessage = null;
    }

    public void onWorldLoad() {
        this.alertedPlayers.clear();
    }

    public void onEntityJoin(Entity entity) {
        if (!PlayerTaggerConfig.enabled) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (entity == mc.thePlayer && PlayerTaggerConfig.firebaseEnabled) {
            TagManager.getInstance().syncFromFirebase(false);
        }
    }

    public void onClientTick() {
        if (!PlayerTaggerConfig.enabled) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        TagManager tagManager = TagManager.getInstance();
        try {
            ++this.checkCooldown;
            if (this.checkCooldown < 20) return;
            this.checkCooldown = 0;
            if (PlayerTaggerConfig.firebaseEnabled) {
                long now = System.currentTimeMillis();
                long intervalMs = (long) (PlayerTaggerConfig.syncIntervalMinutes * 60.0f * 1000.0f);
                if (now - tagManager.getLastSyncTime() >= intervalMs) {
                    tagManager.syncFromFirebase(false);
                }
            }
            if (!PlayerTaggerConfig.alertsEnabled || !tagManager.hasAnyTags()) {
                return;
            }
            List<EntityPlayer> playerList = mc.theWorld.playerEntities;
            if (playerList != null) {
                EntityPlayer[] playersCopy;
                synchronized (playerList) {
                    playersCopy = playerList.toArray(new EntityPlayer[0]);
                }
                for (EntityPlayer player : playersCopy) {
                    if (player == null || player.getName() == null) continue;
                    this.checkAndTriggerAlert(player.getName(), tagManager);
                }
            }
            if (mc.getNetHandler() == null) return;
            Collection<NetworkPlayerInfo> playerInfoMap = mc.getNetHandler().getPlayerInfoMap();
            if (playerInfoMap == null || playerInfoMap.isEmpty()) return;
            NetworkPlayerInfo[] infoArray;
            synchronized (playerInfoMap) {
                infoArray = playerInfoMap.toArray(new NetworkPlayerInfo[0]);
            }
            for (NetworkPlayerInfo info : infoArray) {
                if (info != null && info.getGameProfile() != null && info.getGameProfile().getName() != null) {
                    this.checkAndTriggerAlert(info.getGameProfile().getName(), tagManager);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void checkAndTriggerAlert(String name, TagManager tagManager) {
        try {
            if (name == null || name.isEmpty()) {
                return;
            }
            String clean = name.toLowerCase();
            if (this.alertedPlayers.contains(clean)) {
                return;
            }
            TaggedPlayer tag = tagManager.getTaggedPlayer(name);
            if (tag != null) {
                this.alertedPlayers.add(clean);
                this.showAlert(tag);
            }
        } catch (Exception ignored) {
        }
    }

    private void showAlert(TaggedPlayer tag) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null) {
                return;
            }
            if (PlayerTaggerConfig.alertSound) {
                try {
                    mc.thePlayer.playSound("random.orb", 1.0f, 0.6f);
                } catch (Exception ignored) {
                }
            }
            StringBuilder infoText = new StringBuilder(32);
            if (!tag.getGameMode().isEmpty()) {
                infoText.append(tag.getGameMode());
            }
            if (!tag.getCustomInfo().isEmpty()) {
                if (infoText.length() > 0) {
                    infoText.append(" \u2022 ");
                }
                infoText.append(tag.getCustomInfo());
            }
            if (infoText.length() == 0) {
                infoText.append(tag.getCategory());
            }
            this.activeAlertMessage = "\u00a7c\u00a7l\u26a0\ufe0f WARNUNG: " + tag.getColorCode() + tag.getName() + " \u00a77(" + infoText + ") \u00a7fist in der Runde!";
            this.alertExpireTime = System.currentTimeMillis() + 5000L;
            mc.thePlayer.addChatMessage(new ChatComponentText(this.activeAlertMessage));
        } catch (Exception ignored) {
        }
    }

    public void onRenderOverlay() {
        if (!PlayerTaggerConfig.enabled || !PlayerTaggerConfig.alertsEnabled) {
            return;
        }
        if (this.activeAlertMessage == null || System.currentTimeMillis() > this.alertExpireTime) {
            return;
        }
        try {
            Minecraft mc = Minecraft.getMinecraft();
            FontRenderer font = mc.fontRendererObj;
            if (font == null) {
                return;
            }
            ScaledResolution sr = new ScaledResolution(mc);
            int screenWidth = sr.getScaledWidth();
            int textWidth = font.getStringWidth(this.activeAlertMessage);
            int x = (screenWidth - textWidth) / 2;
            int y = 35;
            Gui.drawRect(x - 8, y - 4, x + textWidth + 8, y + 13, -872415232);
            Gui.drawRect(x - 8, y - 4, x + textWidth + 8, y - 3, -43691);
            font.drawString(this.activeAlertMessage, x, y, 0xFFFFFF);
        } catch (Exception ignored) {
        }
    }
}
