package com.chronofield.mixin;

import com.chronofield.core.FrozenExplosions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Lets Stasis fields hold the part of an explosion that reaches them.
 */
@Mixin(Explosion.class)
public abstract class ServerExplosionMixin {
    @Shadow
    @Final
    private Level level;

    @Shadow
    @Final
    private ObjectArrayList<BlockPos> toBlow;

    @Unique
    private FrozenExplosions.Context chronofield$frozen;

    @Inject(
            method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Explosion$BlockInteraction;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/Holder;)V",
            at = @At("RETURN")
    )
    private void chronofield$takeFrozenContext(CallbackInfo ci) {
        if (this.level instanceof ServerLevel) {
            chronofield$frozen = FrozenExplosions.takeContext();
        }
    }

    @ModifyExpressionValue(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<Entity> chronofield$spareFrozenEntities(List<Entity> entities) {
        if (this.level instanceof ServerLevel serverLevel) {
            return FrozenExplosions.filterEntities(serverLevel, chronofield$frozen, entities);
        }
        return entities;
    }

    @Inject(method = "explode", at = @At("RETURN"))
    private void chronofield$spareFrozenBlocks(CallbackInfo ci) {
        if (this.level instanceof ServerLevel serverLevel) {
            FrozenExplosions.filterBlocks(serverLevel, chronofield$frozen, this.toBlow);
        }
    }

    @Inject(method = "finalizeExplosion", at = @At("RETURN"))
    private void chronofield$holdFrozenPart(boolean spawnParticles, CallbackInfo ci) {
        if (this.level instanceof ServerLevel serverLevel) {
            FrozenExplosions.afterExplode(serverLevel, chronofield$frozen);
            chronofield$frozen = null;
        }
    }
}
