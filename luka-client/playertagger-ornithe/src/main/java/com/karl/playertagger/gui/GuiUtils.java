package com.karl.playertagger.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/**
 * Schedules a {@link GuiScreen} to open on the next client tick (matching OneConfig's GuiUtils.displayScreen)
 * so chat commands like /tag do not get immediately closed when GuiChat finishes closing itself.
 */
public final class GuiUtils {
    private static volatile GuiScreen pendingScreen;

    private GuiUtils() {
    }

    public static void displayScreen(GuiScreen screen) {
        pendingScreen = screen;
    }

    public static void onClientTick() {
        GuiScreen next = pendingScreen;
        if (next != null) {
            pendingScreen = null;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                mc.displayGuiScreen(next);
            }
        }
    }
}
