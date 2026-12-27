package com.karl.playertagger.mixin;

import com.karl.playertagger.PlayerTaggerMod;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class WorldMixin {
    @Inject(method = "spawnEntityInWorld", at = @At("TAIL"))
    private void playertagger$onSpawnEntity(Entity entityIn, CallbackInfoReturnable<Boolean> cir) {
        if (PlayerTaggerMod.alertManager != null) {
            PlayerTaggerMod.alertManager.onEntityJoin(entityIn);
        }
    }
}
