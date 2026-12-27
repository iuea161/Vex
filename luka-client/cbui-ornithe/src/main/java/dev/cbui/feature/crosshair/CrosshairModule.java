package dev.cbui.feature.crosshair;

import dev.cbui.Cbui;
import dev.cbui.feature.FeatureModule;
import dev.cbui.feature.Features;
import dev.cbui.hud.Setting;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.ChatComponentText;

/**
 * Replaces the crosshair with one of three profiles picked by what the player aims at, or restyles the game's own
 * crosshair. Profiles draw a built-in shape or a picture from luka/crosshair (drawn by the player or imported from another crosshair mod's config).
 */
public final class CrosshairModule extends FeatureModule {
  private static final String PLAIN = "Plain crosshair";
  private static final String DRAWINGS = "Imported drawings";
  private static final int NEUTRAL = 0;
  private static final int ALLY = 1;
  private static final int FOE = 2;
  /** Spectator mode exists on this version. */
  private static final boolean HAS_SPECTATOR = true;
  private static final int RESCAN_TICKS = 40;

  public final Setting.Toggle restyle = Setting.showWhen(plain(new Setting.Toggle("Restyle the plain crosshair", false,
      "When no profile applies, draw the game's own crosshair with the options below")), () -> !defaultOn());
  public final Setting.Toggle plainSnap = plainRow(new Setting.Toggle("Plain - snap to centre", true,
      "Line the crosshair up with the window's middle pixel"));
  public final Setting.Toggle plainInvert = plainRow(new Setting.Toggle("Plain - vanilla invert effect", false,
      "Off = solid crisp colour (pure white or chosen colour). On = translucent vanilla colour-inversion blend"));
  public final Setting.Color plainTint = plainRowIf(() -> plainInvert.get(), new Setting.Color("Plain - invert tint", 0xFFFFFFFF,
      "Tint applied to the inverted crosshair"));
  public final Setting.Color plainColour = plainRowIf(() -> !plainInvert.get(), new Setting.Color("Plain - colour", 0xFFFFFFFF,
      "Solid crosshair colour when vanilla invert effect is off"));
  public final Setting.Toggle plainOwnSize = plainRow(new Setting.Toggle("Plain - own size", false,
      "Ignore the GUI scale and use the size below"));
  public final Setting.Slider plainSize = plainRowIf(() -> plainOwnSize.get(), new Setting.Slider("Plain - size", 2F, .5F, 6F, .5F,
      "GUI scale to draw at; 2 is the Normal GUI scale"));
  public final Setting.Toggle plainThird = plainRow(new Setting.Toggle("Plain - third person", true,
      "Also show it in third person"));
  public final Setting.Toggle plainSpectator = HAS_SPECTATOR ? plainRow(new Setting.Toggle("Plain - always in spectator",
      false, "Show it the whole time while spectating, not only over entities and containers")) : null;
  /** Works as a button: switching it on imports once and it turns itself back off on the next tick. */
  public final Setting.Toggle importNow = grouped(DRAWINGS, add(new Setting.Toggle("Import drawn crosshairs now", false,
      "Click to copy drawn crosshairs from another crosshair mod's config into luka/crosshair once; it switches itself back off"
          + " and a chat line says what was found")));

  final CrosshairSet normal = profile(0, "Default", true);
  final CrosshairSet ally = profile(1, "Ally", false);
  final CrosshairSet foe = profile(2, "Foe", false);

  private final CrosshairArt art = new CrosshairArt(mc.mcDataDir);
  private final CrosshairPainter painter = new CrosshairPainter(art);
  private boolean firstRunDone;
  private int rescanIn;
  /** Set when drawing failed once; luka leaves the crosshair to the game until the next launch. */
  private static volatile boolean broken;

  public CrosshairModule() {
    super("Crosshair", false);
  }

  @Override
  public String category() {
    return "HUD";
  }

  public static CrosshairModule active() {
    CrosshairModule module = Features.get(CrosshairModule.class);
    return module != null && module.enabled() ? module : null;
  }

  // ---------------------------------------------------------------- settings

  private <S extends dev.cbui.hud.Setting<?>> S plain(S setting) {
    return grouped(PLAIN, add(setting));
  }

  /** The plain crosshair's own rows: they only matter while Default is off and "Restyle" is on. */
  private <S extends dev.cbui.hud.Setting<?>> S plainRow(S setting) {
    return Setting.showWhen(plain(setting), () -> !defaultOn() && restyle.get());
  }

  private <S extends dev.cbui.hud.Setting<?>> S plainRowIf(java.util.function.BooleanSupplier also, S setting) {
    return Setting.showWhen(plain(setting), () -> !defaultOn() && restyle.get() && also.getAsBoolean());
  }

  /** Default's switch; while it is on, the plain crosshair is never drawn. Null-safe during construction. */
  private boolean defaultOn() {
    return normal == null || normal.on.get();
  }

  private CrosshairSet profile(int slot, String title, boolean on) {
    final CrosshairSet p = new CrosshairSet(slot, title);
    String x = title + " - ";
    String file = CrosshairArt.FILES[slot];
    p.on = main(title, new Setting.Toggle(x + "on", on, slot == 0
        ? "Use this profile; off draws the game's plain crosshair (shows its rows). On shows this profile's rows"
        : "Use this profile for its targets; its rows are listed while it is on"));
    // a profile's rows are listed only while it is switched on; values are kept either way
    final java.util.function.BooleanSupplier live = () -> p.on.get();
    final java.util.function.BooleanSupplier builtIn = () -> live.getAsBoolean() && p.shapeIndex() != CrosshairShapes.IMPORTED;
    p.shape = mainIf(title, live, Setting.tip(new Setting.Choice(x + "shape", "Cross", CrosshairSet.SHAPES),
        "Built-in shape (Cross, T-Shape, Diagonal, Dot, Circle, Box), or the art in luka/crosshair/" + file + ".png"));
    p.invert = mainIf(title, live, new Setting.Toggle(x + "vanilla invert effect", false,
        "Off = solid crisp colour (pure white or your chosen colour). On = translucent vanilla colour-inversion blend"));
    p.colour = mainIf(title, () -> builtIn.getAsBoolean() && !p.invert.get(), new Setting.Color(x + "colour", 0xFFFFFFFF,
        "Solid colour of the crosshair (default: pure white)"));
    p.invertTint = mainIf(title, () -> live.getAsBoolean() && p.invert.get(), new Setting.Color(x + "invert tint", 0xFFFFFFFF,
        "Tint applied while vanilla invert effect is on"));
    p.reach = mainIf(title, builtIn, new Setting.Slider(x + "size / length", 4F, 1F, 31F, 1F,
        "Arm length or radius of the crosshair, in cells"));
    p.lineWidth = mainIf(title, builtIn, new Setting.Slider(x + "thickness", 1F, 1F, 8F, 1F,
        "Thickness of the lines, in cells (supports both odd and even widths)"));
    p.gap = mainIf(title, () -> builtIn.getAsBoolean() && p.isCrossFamily(), new Setting.Slider(x + "middle gap", 0F, 0F, 15F, 1F,
        "Empty cells around the centre (cross shapes)"));
    p.keepMiddle = mainIf(title, () -> builtIn.getAsBoolean() && p.isCrossFamily(), new Setting.Toggle(x + "center dot", false,
        "Draw a dot in the centre even when there is a gap"));
    p.ownSize = mainIf(title, live, new Setting.Toggle(x + "custom scale", false, "Ignore the GUI scale and use the custom scale slider below"));
    p.size = mainIf(title, () -> live.getAsBoolean() && p.ownSize.get(), new Setting.Slider(x + "scale", 2F, .5F, 6F, .25F,
        "Pixel scale to draw at; 2 matches the Normal GUI scale"));
    p.border = mainIf(title, live, new Setting.Toggle(x + "outline", false, "Draw an outline around the crosshair"));
    p.borderWidth = mainIf(title, () -> live.getAsBoolean() && p.border.get(), new Setting.Slider(x + "outline width", .5F, .1F, 2F, .1F,
        "Outline thickness in cells"));
    p.borderColour = mainIf(title, () -> live.getAsBoolean() && p.border.get(), new Setting.Color(x + "outline colour", 0xFF000000, "Outline colour"));
    p.turn = mainIf(title, live, new Setting.Slider(x + "rotation", 0F, 0F, 360F, 1F, "Clockwise rotation in degrees"));
    p.canvas = moreIf(title, builtIn, Setting.tip(new Setting.Choice(x + "canvas", "Auto", CrosshairSet.CANVASES),
        "Drawing grid size for built-in shapes (Auto expands automatically for any length/gap)"));
    p.exact = moreIf(title, () -> live.getAsBoolean() && p.ownSize.get(), new Setting.Toggle(x + "exact sizing", false,
        "Use the exact scale instead of snapping to whole screen pixels"));
    p.lowHealth = moreIf(title, live, new Setting.Toggle(x + "low health tint", false, "Recolour the shape when health is low"));
    p.lowHealthAt = moreIf(title, () -> live.getAsBoolean() && p.lowHealth.get(), new Setting.Slider(x + "low health at", 6F, 1F, 20F, 1F,
        "Health points at or below which the tint applies"));
    p.lowHealthColour = moreIf(title, () -> live.getAsBoolean() && p.lowHealth.get(), new Setting.Color(x + "low health colour", 0xFFFF3C3C, "Colour used at low health"));
    p.bowSpread = moreIf(title, live, new Setting.Toggle(x + "bow spread", false, "Split the crosshair apart while drawing a bow"));
    p.spread = moreIf(title, () -> live.getAsBoolean() && p.bowSpread.get(), new Setting.Slider(x + "spread distance", 3F, 1F, 10F, .1F,
        "How far the pieces start apart, in cells"));
    p.thirdPerson = moreIf(title, live, new Setting.Toggle(x + "third person", true, "Also show it in third person"));
    if (HAS_SPECTATOR) {
      p.spectator = moreIf(title, live, new Setting.Toggle(x + "always in spectator", false,
          "Show it the whole time while spectating, not only over entities and containers"));
    }
    return p;
  }

  /** Renders a live preview of profile {@code slot} (0=Default, 1=Ally, 2=Foe) in the Crosshair settings UI. */
  public void drawSettingsPreview(int slot, float centerX, float centerY, float maxRadius) {
    try {
      CrosshairSet p = slot == 1 ? ally : slot == 2 ? foe : normal;
      if (p.on.get()) {
        painter.drawProfilePreview(p, centerX, centerY, maxRadius);
      } else if (slot == 0 && restyle.get()) {
        painter.drawPlainPreview(plainInvert.get(), plainTint.get(), plainColour.get(),
            plainOwnSize.get(), plainSize.get(), centerX, centerY, maxRadius);
      } else {
        painter.drawPlainPreview(true, 0xFFFFFFFF, 0xFFFFFFFF, false, 2F, centerX, centerY, maxRadius);
      }
    } catch (Throwable ignored) {
      try { painter.restore(); } catch (Throwable ignored2) {}
    }
  }

  /** Whether profile {@code slot} (0=Default, 1=Ally, 2=Foe) is currently enabled. */
  public boolean isProfileActive(int slot) {
    CrosshairSet p = slot == 1 ? ally : slot == 2 ? foe : normal;
    return p.on.get();
  }

  private <S extends dev.cbui.hud.Setting<?>> S main(String group, S setting) {
    return grouped(group, add(setting));
  }

  private <S extends dev.cbui.hud.Setting<?>> S more(String group, S setting) {
    return grouped(group, adv(setting));
  }

  private <S extends dev.cbui.hud.Setting<?>> S mainIf(String group, java.util.function.BooleanSupplier shown, S setting) {
    return Setting.showWhen(main(group, setting), shown);
  }

  private <S extends dev.cbui.hud.Setting<?>> S moreIf(String group, java.util.function.BooleanSupplier shown, S setting) {
    return Setting.showWhen(more(group, setting), shown);
  }

  // ---------------------------------------------------------------- ticking: import switch and file watching

  @Override
  public void tick() {
    try {
      if (!firstRunDone) {
        firstRunDone = true;
        firstImport();
      }
      if (importNow.get()) {
        importNow.set(false);
        importByHand();
      }
      if (--rescanIn <= 0) {
        rescanIn = RESCAN_TICKS;
        art.rescan();
      }
    } catch (Throwable error) {
      Cbui.reportOnce("crosshair files", error);
    }
  }

  /** The very first time, with no art folder yet, quietly pick up drawings another crosshair mod left. */
  private void firstImport() {
    if (art.folder().exists()) return;
    CrosshairArt.Found found = art.importDrawings();
    if (found == null) return;
    CrosshairSet[] profiles = {normal, ally, foe};
    for (int i = 0; i < profiles.length; i++) {
      if (found.copied[i]) profiles[i].shape.set(CrosshairSet.IMPORTED);
    }
  }

  /** The card's switch: copies drawings but never changes a profile's shape; the chat line says what to do. */
  private void importByHand() {
    CrosshairArt.Found found = art.importDrawings();
    String text;
    if (found == null) {
      text = "No drawn crosshairs were found in the config folders or the game folder.";
    } else {
      StringBuilder which = new StringBuilder();
      String[] names = {"Default", "Ally", "Foe"};
      for (int i = 0; i < names.length; i++) {
        if (!found.copied[i]) continue;
        if (which.length() > 0) which.append(", ");
        which.append(names[i]);
      }
      text = "Copied " + found.count() + " crosshair drawing" + (found.count() == 1 ? "" : "s") + " (" + which
          + ") into luka/crosshair. Set a profile's shape to \"Imported art\" to use it.";
    }
    if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText("§5[luka] §f" + text));
  }

  // ---------------------------------------------------------------- drawing

  /**
   * Draws luka's crosshair if one applies. True means luka took charge (drew it, or deliberately hid it) and the
   * caller must not draw its own; false means the caller should draw the usual crosshair. Never throws.
   */
  public static boolean takeOver(boolean vanillaWouldShow, float partialTicks) {
    if (broken) return false;
    CrosshairModule module = active();
    if (module == null) return false;
    try {
      return module.draw(vanillaWouldShow, partialTicks);
    } catch (Throwable error) {
      broken = true;
      Cbui.reportOnce("crosshair", error);
      try {
        module.painter.restore();
      } catch (Throwable ignored) {
        // already reported
      }
      return false;
    }
  }

  private boolean draw(boolean vanillaWouldShow, float partialTicks) {
    EntityPlayerSP player = mc.thePlayer;
    if (player == null || mc.gameSettings == null) return false;
    CrosshairSet profile = pick(player);
    if (profile == null && !restyle.get()) return false;
    if (!vanillaWouldShow && !spectatorWantsIt(player, profile)) return true;
    if (mc.gameSettings.thirdPersonView != 0 && !(profile != null ? profile.thirdPerson.get() : plainThird.get())) {
      return true;
    }
    if (profile != null) {
      boolean low = profile.lowHealth.get() && player.getHealth() <= profile.lowHealthAt.get();
      painter.drawProfile(profile, low, partialTicks);
    } else {
      painter.drawPlain(plainSnap.get(), plainInvert.get(), plainTint.get(), plainColour.get(), plainOwnSize.get(),
          plainSize.get());
    }
    return true;
  }

  /** The game hides the crosshair in spectator mode unless over an entity or container; the switch overrides that. */
  private boolean spectatorWantsIt(EntityPlayerSP player, CrosshairSet profile) {
    Setting.Toggle always = profile != null ? profile.spectator : plainSpectator;
    if (always == null || !always.get() || !player.isSpectator()) return false;
    boolean debugScreen = mc.gameSettings.showDebugInfo && !player.hasReducedDebug() && !mc.gameSettings.reducedDebugInfo;
    return !debugScreen;
  }

  /** The profile for the aimed-at entity, falling back to Default; null when Default is off too. */
  private CrosshairSet pick(EntityPlayerSP player) {
    Entity target = mc.objectMouseOver != null ? mc.objectMouseOver.entityHit : null;
    int side = sideOf(player, target);
    CrosshairSet chosen = side == ALLY ? ally : side == FOE ? foe : normal;
    if (!chosen.on.get()) chosen = normal;
    return chosen.on.get() ? chosen : null;
  }

  private static int sideOf(EntityPlayer player, Entity target) {
    if (target == null || target == player || target.isInvisible() || !(target instanceof EntityLivingBase)) return NEUTRAL;
    Team mine = player.getTeam();
    Team theirs = ((EntityLivingBase) target).getTeam();
    if (mine != null && theirs != null) return mine.isSameTeam(theirs) ? ALLY : FOE;
    if (target instanceof EntityAnimal || target instanceof EntityAmbientCreature || target instanceof EntityWaterMob) {
      return ALLY;
    }
    if (target instanceof IMob || target instanceof EntityPlayer) return FOE;
    return NEUTRAL;
  }
}
