package com.chronofield.client.mixin;

import com.chronofield.client.ClientFieldCache;
import com.chronofield.client.ClientParticleRewind;
import com.chronofield.client.GateIllusions;
import com.chronofield.core.StasisEdge;
import com.chronofield.mixin.LivingEntityAccessor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirrors TemporalTickScheduler on ClientLevel#tickNonPassenger for MC 1.21.1.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Unique
    private record BurstStartPose(double x, double y, double z, float yRot, float xRot) {}

    @Unique
    private static final ThreadLocal<Boolean> CHRONOFIELD$IN_EXTRA_CLIENT_TICK = ThreadLocal.withInitial(() -> false);
    @Unique
    private static final ThreadLocal<Integer> CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS = ThreadLocal.withInitial(() -> 0);
    @Unique
    private static final ThreadLocal<BurstStartPose> CHRONOFIELD$BURST_START_POSE = new ThreadLocal<>();

    @Unique
    private static final ThreadLocal<StasisEdge.Flight> CHRONOFIELD$FLIGHT = new ThreadLocal<>();

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void chronofield$onClientTickNonPassengerHead(Entity entity, CallbackInfo ci) {
        if (CHRONOFIELD$IN_EXTRA_CLIENT_TICK.get()) {
            CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
            CHRONOFIELD$FLIGHT.remove();
            return;
        }
        if (!ClientFieldCache.hasAnyActiveEffect()) {
            CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
            CHRONOFIELD$FLIGHT.remove();
            return;
        }

        CHRONOFIELD$BURST_START_POSE.remove();
        ClientFieldCache.ClientTickDecision decision = ClientFieldCache.evaluateClientEntityTick(entity);
        if (decision.ticksToRun() <= 0) {
            CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
            CHRONOFIELD$FLIGHT.remove();

            if (decision.stasis()) {
                entity.setDeltaMovement(Vec3.ZERO);
                entity.setOldPosAndRot();
            } else if (decision.rewind()) {
                double dist;
                entity.setDeltaMovement(Vec3.ZERO);
                boolean syncedThisTick = ClientFieldCache.consumeRewindSyncedThisTick(entity.getId());
                if (!syncedThisTick) {
                    entity.setOldPosAndRot();
                    dist = 0.0;
                } else {
                    dist = Math.hypot(entity.getX() - entity.xo, entity.getZ() - entity.zo);
                }

                if (entity instanceof LivingEntity living) {
                    LivingEntityAccessor accessor = (LivingEntityAccessor) living;
                    boolean animSynced = ClientFieldCache.consumeRewindAnimSyncedThisTick(entity.getId());
                    if (!animSynced) {
                        float targetWalkSpeed = (float) Math.min(dist * 4.0, 1.0);
                        living.walkAnimation.update(targetWalkSpeed, 0.4f);
                        living.yBodyRotO = living.yBodyRot;
                    }
                    living.yHeadRotO = living.yHeadRot;
                    int headSteps = accessor.chronofield$getLerpHeadSteps();
                    if (headSteps > 0) {
                        accessor.chronofield$lerpHeadRotationStep(headSteps, accessor.chronofield$getLerpYHeadRot());
                        accessor.chronofield$setLerpHeadSteps(headSteps - 1);
                    }
                    if (!animSynced) {
                        float yawDiff = wrapDegrees(entity.getYRot() - living.yBodyRot);
                        living.yBodyRot += yawDiff * 0.35f;
                        float headBodyDiff = wrapDegrees(living.yHeadRot - living.yBodyRot);
                        if (headBodyDiff > 75.0f) {
                            living.yBodyRot = living.yHeadRot - 75.0f;
                        } else if (headBodyDiff < -75.0f) {
                            living.yBodyRot = living.yHeadRot + 75.0f;
                        }
                    }
                    if (living.getHealth() > 0.0f) {
                        accessor.chronofield$setDead(false);
                        living.deathTime = 0;
                    }
                }
                entity.tickCount++;
            }
            ci.cancel();
            return;
        }

        CHRONOFIELD$FLIGHT.set(ClientFieldCache.hasOperationalStasisField() ? StasisEdge.watch(entity) : null);
        int extra = decision.ticksToRun() - 1;
        if (extra > 0) {
            if (entity instanceof LivingEntity) {
                CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
            } else {
                CHRONOFIELD$BURST_START_POSE.set(new BurstStartPose(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot()));
                CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(extra);
            }
        } else {
            CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
        }
    }

    @Inject(method = "tickNonPassenger", at = @At("RETURN"))
    private void chronofield$onClientTickNonPassengerReturn(Entity entity, CallbackInfo ci) {
        int extra = CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.get();
        StasisEdge.Flight flight = CHRONOFIELD$FLIGHT.get();
        CHRONOFIELD$FLIGHT.remove();
        if (flight != null && ClientFieldCache.freezeAtStasisEdge(entity, flight)) {
            CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
            CHRONOFIELD$BURST_START_POSE.remove();
            return;
        }
        if (extra <= 0 || CHRONOFIELD$IN_EXTRA_CLIENT_TICK.get()) return;

        BurstStartPose startPose = CHRONOFIELD$BURST_START_POSE.get();
        CHRONOFIELD$BURST_START_POSE.remove();
        CHRONOFIELD$PENDING_EXTRA_CLIENT_TICKS.set(0);
        CHRONOFIELD$IN_EXTRA_CLIENT_TICK.set(true);
        try {
            ClientLevel self = (ClientLevel) (Object) this;
            for (int i = 0; i < extra; i++) {
                if (entity.isRemoved() || !entity.isAlive()) break;
                StasisEdge.Flight extraFlight = ClientFieldCache.hasOperationalStasisField() ? StasisEdge.watch(entity) : null;
                self.tickNonPassenger(entity);
                if (extraFlight != null && ClientFieldCache.freezeAtStasisEdge(entity, extraFlight)) {
                    break;
                }
            }
        } finally {
            CHRONOFIELD$IN_EXTRA_CLIENT_TICK.set(false);
        }

        if (startPose != null && !entity.isRemoved()) {
            entity.xo = startPose.x();
            entity.yo = startPose.y();
            entity.zo = startPose.z();
            entity.xOld = startPose.x();
            entity.yOld = startPose.y();
            entity.zOld = startPose.z();
            entity.yRotO = startPose.yRot();
            entity.xRotO = startPose.xRot();
        }
    }

    /** A replayed Chronometer Gate run keeps its picture of a block while the server updates the real one. */
    @ModifyVariable(method = "setServerVerifiedBlockState", at = @At("HEAD"), argsOnly = true)
    private BlockState chronofield$keepGateReplay(BlockState state, BlockPos pos) {
        return GateIllusions.onServerState((ClientLevel) (Object) this, pos, state);
    }

    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V", at = @At("HEAD"))
    private void chronofield$onAddParticle(
            ParticleOptions options, boolean force,
            double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci
    ) {
        ClientParticleRewind.onParticleAdded(options, x, y, z, vx, vy, vz);
    }

    @Unique
    private static float wrapDegrees(float deg) {
        float d = deg % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }
}
