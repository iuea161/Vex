package dev.cbui.hud.module;

import dev.cbui.hud.Anchor;

/** Time since the game was started, as h:mm. The hide and colour rules use the minutes. */
public final class SessionModule extends ValueModule {
  private final long start = System.currentTimeMillis();
  private long lastMinutes = -1;

  public SessionModule() { super("Session Time", false, Anchor.TOP_RIGHT, -5, 93, "played", "1:23", new Range(600, 5, 60, GREEN, 180, ORANGE)); }

  @Override public void tick() {
    long minutes = (System.currentTimeMillis() - start) / 60000L;
    if (minutes == lastMinutes) return;
    lastMinutes = minutes;
    long rest = minutes % 60;
    value(minutes, minutes / 60 + (rest < 10 ? ":0" : ":") + rest);
  }
}
