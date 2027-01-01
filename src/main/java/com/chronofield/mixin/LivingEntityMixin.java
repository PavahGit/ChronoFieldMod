package com.chronofield.mixin;

import com.chronofield.core.ChronoFieldTags;
import com.chronofield.core.TemporalTickScheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    /** Arrows collected by anyone and items collected by mobs are theirs to keep. */
    @Inject(method = "take", at = @At("HEAD"))
    private void chronofield$onTake(Entity taken, int count, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level() instanceof ServerLevel level
                && (taken instanceof AbstractArrow || (taken instanceof ItemEntity && !(self instanceof Player)))) {
            TemporalTickScheduler.onEntityConsumed(level, taken);
        }
    }
}
