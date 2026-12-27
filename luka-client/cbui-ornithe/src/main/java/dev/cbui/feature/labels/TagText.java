package dev.cbui.feature.labels;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Name tag text without going through the font letter by letter every frame (2026-12-24, profiler: tags 22 % of a
 * frame). A text is drawn by the font once, and what the font sends to the screen (quads, colour, font page) is noted.
 * Until the cache is emptied (every second) it is repeated as one draw per font page. Anything that cannot be noted
 * completely (underline, obfuscated letters, another font path) keeps being drawn by the font as before.
 */
public final class TagText {
  /** True while a text is being noted; read by the capture mixins. */
  public static boolean recording;

  private static final class Run {
    int texture;
    int[] data = new int[192];
    int size;
  }

  private static final class Cached {
    final ArrayList<Run> runs = new ArrayList<>(2);
    boolean usable = true;
  }

  private static final HashMap<String, Cached> CACHE = new HashMap<>();
  private static final StringBuilder KEY = new StringBuilder(64);
  private static long clearedAt;
  private static Cached current;
  private static int colour, texture;
  private static boolean colourSeen;

  private TagText() {}

  static void draw(boolean fast, FontRenderer font, String text, float x, float y, int argb, boolean shadow) {
    if (!fast || text.indexOf("\u00a7k") >= 0) {
      font.drawString(text, x, y, argb, shadow);
      return;
    }
    long now = System.currentTimeMillis();
    if (now - clearedAt > 1000L || CACHE.size() > 2048) {
      CACHE.clear();
      clearedAt = now;
    }
    KEY.setLength(0);
    KEY.append(text).append('\u0000').append(argb).append(shadow ? 's' : 'p').append(x).append(',').append(y)
        .append(',').append(System.identityHashCode(font));
    String key = KEY.toString();
    Cached hit = CACHE.get(key);
    if (hit == null) {
      record(key, font, text, x, y, argb, shadow);
    } else if (hit.usable) {
      replay(hit);
    } else {
      font.drawString(text, x, y, argb, shadow);
    }
  }

  private static void record(String key, FontRenderer font, String text, float x, float y, int argb, boolean shadow) {
    Cached made = new Cached();
    current = made;
    colourSeen = false;
    texture = -1;
    recording = true;
    try {
      font.drawString(text, x, y, argb, shadow);
    } finally {
      recording = false;
      current = null;
    }
    int quads = 0;
    for (int i = 0; i < made.runs.size(); i++) quads += made.runs.get(i).size / 24;
    if (quads < visible(text) * (shadow ? 2 : 1)) made.usable = false;
    CACHE.put(key, made);
  }

  /** Letters that must show up as at least one quad each. */
  private static int visible(String text) {
    int count = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '\u00a7') i++;
      else if (c != ' ' && c != '\u00a0') count++;
    }
    return count;
  }

  private static void replay(Cached cached) {
    GlStateManager.enableAlpha();
    Tessellator tessellator = Tessellator.getInstance();
    WorldRenderer buffer = tessellator.getWorldRenderer();
    for (int i = 0, n = cached.runs.size(); i < n; i++) {
      Run run = cached.runs.get(i);
      GlStateManager.bindTexture(run.texture);
      buffer.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
      buffer.addVertexData(run.size == run.data.length ? run.data : (run.data = java.util.Arrays.copyOf(run.data, run.size)));
      tessellator.draw();
    }
    // the draw leaves the current colour undefined; make the cached state match again
    GlStateManager.color(0f, 0f, 0f, 0f);
    GlStateManager.color(1f, 1f, 1f, 1f);
  }

  public static void colour(float r, float g, float b, float a) {
    colour = channel(a) << 24 | channel(b) << 16 | channel(g) << 8 | channel(r);
    colourSeen = true;
  }

  public static void texture(int id) {
    texture = id;
  }

  private static int channel(float value) {
    return Math.max(0, Math.min(255, (int) (value * 255f + 0.5f)));
  }

  private static Run run(Cached into, int vertices) {
    Run run = into.runs.isEmpty() ? null : into.runs.get(into.runs.size() - 1);
    if (run == null || run.texture != texture) {
      run = new Run();
      run.texture = texture;
      into.runs.add(run);
    }
    if (run.size + vertices * 6 > run.data.length) {
      run.data = java.util.Arrays.copyOf(run.data, Math.max(run.data.length * 2, run.size + vertices * 6));
    }
    return run;
  }

  /** One finished buffer on its way to the screen. */
  public static void quads(WorldRenderer source) {
    Cached into = current;
    int count = source.getVertexCount();
    if (into == null || count == 0) return;
    if (source.getDrawMode() != 7 || source.getVertexFormat() != DefaultVertexFormats.POSITION_TEX
        && !source.getVertexFormat().equals(DefaultVertexFormats.POSITION_TEX) || !colourSeen || texture < 0) {
      into.usable = false;
      return;
    }
    Run run = run(into, count);
    ByteBuffer bytes = source.getByteBuffer();
    for (int v = 0; v < count; v++) {
      int at = v * 20;
      for (int k = 0; k < 5; k++) run.data[run.size++] = bytes.getInt(at + k * 4);
      run.data[run.size++] = colour;
    }
  }
}
