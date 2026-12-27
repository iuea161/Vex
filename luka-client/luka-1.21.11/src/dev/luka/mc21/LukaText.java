package dev.luka.mc21;

import net.minecraft.class_11719;
import net.minecraft.class_2561;
import net.minecraft.class_2583;
import net.minecraft.class_2960;

/** Smooth Retina-oversampled Roboto TrueType font helpers for Luka Client 1.21.11. */
public final class LukaText {
  public static final class_2583 REGULAR = class_2583.field_24360.method_27704(
      new class_11719.class_11721(class_2960.method_60655("luka21", "ui")));
  public static final class_2583 BOLD = class_2583.field_24360.method_27704(
      new class_11719.class_11721(class_2960.method_60655("luka21", "ui_bold")));

  // The HUD asks for the same few strings every frame: keep the built text instead of making a new one each time.
  private static final java.util.Map<String, class_2561> UI = new java.util.HashMap<>(), BOLDS = new java.util.HashMap<>();

  private static class_2561 cached(java.util.Map<String, class_2561> map, String text, class_2583 style) {
    class_2561 built = map.get(text);
    if (built == null) {
      if (map.size() >= 512) map.clear();
      built = class_2561.method_43470(text).method_10862(style);
      map.put(text, built);
    }
    return built;
  }

  private LukaText() {}

  public static class_2561 ui(String text) {
    return cached(UI, text, REGULAR);
  }

  public static class_2561 bold(String text) {
    return cached(BOLDS, text, BOLD);
  }
}
