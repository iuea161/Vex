package dev.luka.mc26;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Smooth Retina-oversampled Roboto TrueType font helpers for Luka Client 26.4 UI & HUD. */
public final class LukaText {
  public static final Style REGULAR = Style.EMPTY.withFont(
      new FontDescription.Resource(Identifier.fromNamespaceAndPath("luka26", "ui")));
  public static final Style BOLD = Style.EMPTY.withFont(
      new FontDescription.Resource(Identifier.fromNamespaceAndPath("luka26", "ui_bold")));

  // The HUD asks for the same few strings every frame: keep the built text instead of making a new one each time.
  private static final java.util.Map<String, Component> UI = new java.util.HashMap<>(), BOLDS = new java.util.HashMap<>();

  private static Component cached(java.util.Map<String, Component> map, String text, Style style) {
    Component built = map.get(text);
    if (built == null) {
      if (map.size() >= 512) map.clear();
      built = Component.literal(text).withStyle(style);
      map.put(text, built);
    }
    return built;
  }

  private LukaText() {}

  public static Component ui(String text) {
    return cached(UI, text, REGULAR);
  }

  public static Component bold(String text) {
    return cached(BOLDS, text, BOLD);
  }
}
