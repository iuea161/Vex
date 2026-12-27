package dev.cbui.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla 1.8.9's 1-millisecond integer-truncated {@link Timer#updateTimer()} clock
 * ({@code System.nanoTime() / 1_000_000L}) with true monotonic nanosecond precision and a double-precision
 * partial-tick accumulator.
 *
 * <p>At high FPS (1000-3500+ FPS), vanilla's 1 ms truncation leaves {@code renderPartialTicks} frozen for
 * multiple consecutive frames and then jumps by a full millisecond, causing visible velocity judder on
 * 144/165/240+ Hz displays. Keeping the exact 20.000 TPS tick rate while advancing {@code renderPartialTicks}
 * smoothly every frame eliminates interpolation staircase artifacts without affecting game speed.
 * Subclasses such as SubFrame's {@code FrozenTimer} are left untouched.
 */
@Mixin(Timer.class)
public abstract class SmoothTimerMixin {
  @Shadow float ticksPerSecond;
  @Shadow private double lastHRTime;
  @Shadow public int elapsedTicks;
  @Shadow public float renderPartialTicks;
  @Shadow public float timerSpeed;
  @Shadow public float elapsedPartialTicks;
  @Shadow private long lastSyncSysClock;
  @Shadow private long lastSyncHRClock;

  @Unique private boolean cbui$hasNs;
  @Unique private long cbui$lastNs;
  @Unique private double cbui$partialAccum;

  @Inject(method = "updateTimer", at = @At("HEAD"), cancellable = true)
  private void cbui$smoothUpdateTimer(CallbackInfo ci) {
    // Preserve custom Timer subclasses (e.g. SubFrame's FrozenTimer during replay playback/rendering).
    if (((Object) this).getClass() != Timer.class) {
      return;
    }
    long nowNs = System.nanoTime();
    long sysMs = Minecraft.getSystemTime();
    double nowSec = nowNs * 1.0E-9;
    this.lastSyncSysClock = sysMs;
    this.lastSyncHRClock = nowNs / 1_000_000L;
    this.lastHRTime = nowSec;

    if (!this.cbui$hasNs) {
      this.cbui$hasNs = true;
      this.cbui$lastNs = nowNs;
      this.cbui$partialAccum = this.elapsedPartialTicks;
      this.elapsedTicks = 0;
      this.renderPartialTicks = this.elapsedPartialTicks;
      ci.cancel();
      return;
    }

    long dtNs = nowNs - this.cbui$lastNs;
    this.cbui$lastNs = nowNs;
    double deltaSec = dtNs <= 0L ? 0.0 : Math.min(1.0, dtNs * 1.0E-9);

    // If external code reset or modified elapsedPartialTicks directly, honour it.
    if (Math.abs((double) this.elapsedPartialTicks - this.cbui$partialAccum) > 1.0E-4) {
      this.cbui$partialAccum = this.elapsedPartialTicks;
    }

    this.cbui$partialAccum += deltaSec * (double) this.timerSpeed * (double) this.ticksPerSecond;
    int ticks = (int) this.cbui$partialAccum;
    this.cbui$partialAccum -= ticks;
    if (ticks > 10) {
      ticks = 10;
    }
    this.elapsedTicks = ticks;
    this.elapsedPartialTicks = (float) this.cbui$partialAccum;
    this.renderPartialTicks = this.elapsedPartialTicks;
    ci.cancel();
  }
}
