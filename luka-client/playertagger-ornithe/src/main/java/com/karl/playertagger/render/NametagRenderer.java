package com.karl.playertagger.render;

import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.data.TaggedPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Team;
import org.lwjgl.opengl.GL11;

public class NametagRenderer {
    private boolean localPlayerRenderedInPre = false;

    public void onRenderPlayerPre(EntityPlayer entityPlayer) {
        if (entityPlayer == Minecraft.getMinecraft().thePlayer) {
            this.localPlayerRenderedInPre = false;
        }
    }

    /**
     * @return true if vanilla nametag rendering should be cancelled (handled here).
     */
    public boolean onRenderLivingName(EntityLivingBase entity, double x, double y, double z) {
        if (!PlayerTaggerConfig.enabled || !PlayerTaggerConfig.nametagTagging) {
            return false;
        }
        if (!(entity instanceof EntityPlayer)) {
            return false;
        }
        TagManager tagManager = TagManager.getInstance();
        if (!tagManager.hasAnyTags()) {
            return false;
        }
        EntityPlayer player = (EntityPlayer) entity;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) {
            return false;
        }
        TaggedPlayer tag = tagManager.getTaggedPlayer(player.getName());
        if (tag == null) {
            return false;
        }
        if (!this.canRenderNameVanilla(player, mc.thePlayer)) {
            return false;
        }
        double distSq = player.getDistanceSqToEntity(mc.thePlayer);
        float maxDist = player.isSneaking() ? 32.0f : 64.0f;
        if (distSq >= (double) (maxDist * maxDist)) {
            return false;
        }
        if (player == mc.thePlayer) {
            this.localPlayerRenderedInPre = true;
            if (mc.gameSettings.thirdPersonView == 0) {
                return true;
            }
            this.renderVanillaStyleNametag(player, tag, x, y, z);
        } else {
            this.renderVanillaStyleNametag(player, tag, x, y, z);
        }
        return true;
    }

    public void onRenderPlayerPost(EntityPlayer player, double x, double y, double z) {
        if (!PlayerTaggerConfig.enabled || !PlayerTaggerConfig.nametagTagging) {
            return;
        }
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (player == mc.thePlayer && mc.gameSettings.thirdPersonView > 0 && !this.localPlayerRenderedInPre) {
                TagManager tagManager = TagManager.getInstance();
                if (!tagManager.hasAnyTags()) {
                    return;
                }
                TaggedPlayer tag = tagManager.getTaggedPlayer(player.getName());
                if (tag != null && this.canRenderNameVanilla(player, mc.thePlayer)) {
                    double distSq = player.getDistanceSqToEntity(mc.thePlayer);
                    float maxDist = player.isSneaking() ? 32.0f : 64.0f;
                    if (distSq < (double) (maxDist * maxDist)) {
                        this.renderVanillaStyleNametag(player, tag, x, y, z);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private boolean canRenderNameVanilla(EntityPlayer player, EntityPlayerSP self) {
        if (player.isSpectator()) {
            return false;
        }
        if (player != self) {
            Team team = player.getTeam();
            Team ownTeam = self.getTeam();
            if (team != null) {
                Team.EnumVisible visible = team.getNameTagVisibility();
                switch (visible) {
                    case ALWAYS:
                        return true;
                    case NEVER:
                        return false;
                    case HIDE_FOR_OTHER_TEAMS:
                        return ownTeam == null || team.isSameTeam(ownTeam);
                    case HIDE_FOR_OWN_TEAM:
                        return ownTeam == null || !team.isSameTeam(ownTeam);
                }
                return true;
            }
        }
        return Minecraft.isGuiEnabled()
                && player != Minecraft.getMinecraft().getRenderManager().livingPlayer
                && !player.isInvisibleToPlayer(self)
                && player.riddenByEntity == null;
    }

    private void renderVanillaStyleNametag(EntityPlayer player, TaggedPlayer tag, double x, double y, double z) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            RenderManager rm = mc.getRenderManager();
            if (rm == null) {
                return;
            }
            FontRenderer font = mc.fontRendererObj;
            if (font == null) {
                return;
            }
            boolean sneaking = player.isSneaking();
            float f1 = 0.02666667f;
            float yOffset = player.height + 0.5f;
            float viewY = rm.playerViewY;
            float viewX = rm.playerViewX;
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) x, (float) y + yOffset, (float) z);
            GL11.glNormal3f(0.0f, 1.0f, 0.0f);
            GlStateManager.rotate(-viewY, 0.0f, 1.0f, 0.0f);
            GlStateManager.rotate(viewX, 1.0f, 0.0f, 0.0f);
            GlStateManager.scale(-f1, -f1, f1);
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            String badge = PlayerTaggerConfig.showSubBadge ? tag.getFormattedBadge() : "";
            String name = PlayerTaggerConfig.colorNametag ? tag.getFormattedName() : player.getDisplayName().getFormattedText();
            if (!badge.isEmpty()) {
                this.drawBadgeLine(font, badge, -11);
                this.drawBadgeLine(font, name, 1);
            } else {
                String icon = tag.getIcon();
                String singleLine = icon == null || icon.isEmpty() ? name : icon + " " + name;
                this.drawBadgeLine(font, singleLine, -1);
            }
            if (!sneaking) {
                GlStateManager.enableDepth();
                GlStateManager.depthMask(true);
                if (!badge.isEmpty()) {
                    int badgeWidth = font.getStringWidth(badge) / 2;
                    this.drawBrightLine(font, badge, badgeWidth, -11);
                    int nameWidth = font.getStringWidth(name) / 2;
                    this.drawBrightLine(font, name, nameWidth, 1);
                } else {
                    String icon = tag.getIcon();
                    String singleLine = icon == null || icon.isEmpty() ? name : icon + " " + name;
                    int singleWidth = font.getStringWidth(singleLine) / 2;
                    this.drawBrightLine(font, singleLine, singleWidth, -1);
                }
            }
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            GlStateManager.popMatrix();
        } catch (Exception ignored) {
        }
    }

    private void drawBadgeLine(FontRenderer font, String line, int y) {
        int w = font.getStringWidth(line) / 2;
        GlStateManager.disableTexture2D();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer wr = tessellator.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(-w - 1, y, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        wr.pos(-w - 1, y + 8, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        wr.pos(w + 1, y + 8, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        wr.pos(w + 1, y, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        tessellator.draw();
        GlStateManager.enableTexture2D();
        font.drawString(line, -w, y, 0x20FFFFFF);
    }

    private void drawBrightLine(FontRenderer font, String line, int w, int y) {
        font.drawString(line, -w, y, -1);
    }
}
