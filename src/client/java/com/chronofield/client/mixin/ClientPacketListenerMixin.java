package com.chronofield.client.mixin;

import com.chronofield.client.ClientFieldCache;
import com.chronofield.client.GateIllusions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ensures entities without active interpolation (Arrows, Items, PrimedTnt, FallingBlocks)
 * preserve xo/yo/zo = previous position right before a Rewind teleport packet updates x/y/z,
 * enabling smooth sub-tick interpolation while flying backwards.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Shadow
    private ClientLevel level;

    @Inject(
            method = "handleTeleportEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;lerpTo(DDDFFI)V"
            )
    )
    private void chronofield$beforeRewindPositionSync(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
        if (this.level == null) return;
        Entity entity = this.level.getEntity(packet.getId());
        if (entity == null) return;

        if (ClientFieldCache.isEntityInRewindField(entity) && !(entity instanceof LivingEntity)) {
            entity.setOldPosAndRot();
            ClientFieldCache.markEntityRewindSyncedThisTick(entity.getId());
        }
    }

    @Inject(method = "handleLevelChunkWithLight", at = @At("RETURN"))
    private void chronofield$onChunkData(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
        GateIllusions.onChunkData(this.level, packet.getX(), packet.getZ());
    }

    @Inject(method = "handleLogin", at = @At("RETURN"))
    private void chronofield$onHandleLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
        ClientFieldCache.clearForDimension(this.level != null ? this.level.dimension() : null);
    }

    @Inject(method = "handleRespawn", at = @At("RETURN"))
    private void chronofield$onHandleRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
        ClientFieldCache.clearForDimension(this.level != null ? this.level.dimension() : null);
    }
}
