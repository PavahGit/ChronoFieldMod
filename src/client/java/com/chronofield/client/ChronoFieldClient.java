package com.chronofield.client;

import com.chronofield.ChronoFieldMod;
import com.chronofield.client.render.ChronophageModel;
import com.chronofield.client.render.ChronophageRenderer;
import com.chronofield.client.render.EchoPhantomRenderer;
import com.chronofield.client.render.ChronoFieldWorldRenderer;
import com.chronofield.client.render.ForesightRenderer;
import com.chronofield.client.render.PhaseCaliperHud;
import com.chronofield.client.screen.ChronoAnchorScreen;
import com.chronofield.block.EraShifterBlockEntity;
import com.chronofield.client.screen.ChronoGateScreen;
import com.chronofield.client.screen.EraShifterScreen;
import com.chronofield.core.FrozenFluids;
import com.chronofield.core.TemporalTickScheduler;
import com.chronofield.network.EntityStasisSyncPayload;
import com.chronofield.network.EntityTimeOverridePayload;
import com.chronofield.network.FieldRemovePayload;
import com.chronofield.network.FieldSyncPayload;
import com.chronofield.network.ForesightSyncPayload;
import com.chronofield.network.GateReplayPayload;
import com.chronofield.network.OpenAnchorScreenPayload;
import com.chronofield.network.OpenEraScreenPayload;
import com.chronofield.network.OpenGateScreenPayload;
import com.chronofield.network.ReleaseDelayedPayload;
import com.chronofield.network.RewindEffectPayload;
import com.chronofield.network.RewindEntityAnimPayload;
import com.chronofield.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public class ChronoFieldClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // 1. Register EchoPhantomEntity, ChronoOrbEntity & Chronophage model/renderer
        EntityModelLayerRegistry.registerModelLayer(ChronophageModel.LAYER, ChronophageModel::createBodyLayer);
        EntityRendererRegistry.register(ModRegistry.ECHO_PHANTOM_ENTITY, EchoPhantomRenderer::new);
        EntityRendererRegistry.register(ModRegistry.CHRONO_ORB_ENTITY, ThrownItemRenderer::new);
        EntityRendererRegistry.register(ModRegistry.RETURN_PEARL_ENTITY, ThrownItemRenderer::new);
        EntityRendererRegistry.register(ModRegistry.CHRONOPHAGE_ENTITY, ChronophageRenderer::new);

        // 2. Register HUD overlay, Phase Caliper telemetry HUD & world-space field renderer
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> PhaseCaliperHud.extractHud(graphics));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (context.consumers() == null || context.matrixStack() == null) return;
            ChronoFieldWorldRenderer.renderFieldVisuals(
                    context.camera(),
                    context.frustum(),
                    context.world(),
                    context.tickCounter().getGameTimeDeltaPartialTick(false),
                    context.consumers()
            );
        });

        // 3. Advance client tick accumulators on START_CLIENT_TICK (BEFORE ClientLevel.tickEntities)
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.level == null) {
                ClientFieldCache.clear();
                GateIllusions.clear();
                // Otherwise only pruned while a world is drawn, which would keep the left one in memory
                ChronoFieldWorldRenderer.ERA_SHIFTERS.clear();
            } else if (!client.isPaused()) {
                ClientFieldCache.onClientTick(client.level);
                GateIllusions.tick(client.level, client.player);
            }
        });

        // Arrows from a Delay bow wait for this key
        KeyMapping releaseDelayed = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.chronofield.release_delayed", InputConstants.Type.KEYSYM, InputConstants.KEY_R,
                "key.categories.chronofield"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean pressed = false;
            while (releaseDelayed.consumeClick()) pressed = true;
            if (pressed && client.player != null && ClientPlayNetworking.canSend(ReleaseDelayedPayload.TYPE)) {
                ClientPlayNetworking.send(ReleaseDelayedPayload.INSTANCE);
            }
        });

        // Hook client-side BlockEntity ticking into ClientFieldCache (O(1) fast exit when no fields exist)
        TemporalTickScheduler.setClientBlockEntityEvaluator(ClientFieldCache::evaluateClientBlockEntityTicks);
        // Frozen water and lava hold up the local player the same way the server sees it
        FrozenFluids.setClientQuery(ClientFieldCache::isFluidFrozenAt);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientFieldCache.clear();
            ForesightRenderer.clear();
            GateIllusions.clear();
        });

        // 4. Register S2C packet receivers
        ClientPlayNetworking.registerGlobalReceiver(FieldSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientFieldCache.handleSync(payload)));

        ClientPlayNetworking.registerGlobalReceiver(FieldRemovePayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientFieldCache.handleRemove(payload)));

        ClientPlayNetworking.registerGlobalReceiver(EntityStasisSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientFieldCache.handleEntityStasisSync(payload)));

        ClientPlayNetworking.registerGlobalReceiver(EntityTimeOverridePayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientFieldCache.handleEntityTimeOverride(payload)));

        ClientPlayNetworking.registerGlobalReceiver(ForesightSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ForesightRenderer.handleSync(payload)));

        ClientPlayNetworking.registerGlobalReceiver(GateReplayPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (context.client().level != null) GateIllusions.handle(context.client().level, payload);
                }));

        ClientPlayNetworking.registerGlobalReceiver(OpenAnchorScreenPayload.TYPE, (payload, context) ->
                context.client().execute(() -> Minecraft.getInstance().setScreen(new ChronoAnchorScreen(payload))));

        ClientPlayNetworking.registerGlobalReceiver(OpenGateScreenPayload.TYPE, (payload, context) ->
                context.client().execute(() -> Minecraft.getInstance().setScreen(new ChronoGateScreen(payload))));

        ClientPlayNetworking.registerGlobalReceiver(OpenEraScreenPayload.TYPE, (payload, context) ->
                context.client().execute(() -> Minecraft.getInstance().setScreen(new EraShifterScreen(payload))));

        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
            if (blockEntity instanceof EraShifterBlockEntity shifter) ChronoFieldWorldRenderer.ERA_SHIFTERS.add(shifter);
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> ClientFieldCache.forgetEntity(entity.getId()));

        ClientPlayNetworking.registerGlobalReceiver(RewindEffectPayload.TYPE, (payload, context) ->
                context.client().execute(() -> spawnRewindParticles(payload)));

        ClientPlayNetworking.registerGlobalReceiver(RewindEntityAnimPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level != null) {
                        ClientFieldCache.handleRewindEntityAnim(mc.level, payload);
                    }
                }));

        ChronoFieldMod.LOGGER.info("ChronoField client initialized.");
    }

    private static void spawnRewindParticles(RewindEffectPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        var rand = mc.level.getRandom();
        int count = Math.max(4, Math.min(32, payload.particleCount()));
        ClientParticleRewind.runSuppressed(() -> {
            for (int i = 0; i < count; i++) {
                double angle = rand.nextDouble() * Math.PI * 2.0;
                double r = 0.6 + rand.nextDouble() * 1.4;
                double dy = (rand.nextDouble() - 0.5) * 1.2;
                double sx = payload.x() + Math.cos(angle) * r;
                double sy = payload.y() + dy;
                double sz = payload.z() + Math.sin(angle) * r;
                // Velocity pointed inward -> reverse-implosion visual effect!
                double vx = (payload.x() - sx) * 0.18;
                double vy = (payload.y() - sy) * 0.18;
                double vz = (payload.z() - sz) * 0.18;
                mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, sx, sy, sz, vx, vy, vz);
            }
        });

        if (rand.nextInt(4) == 0) {
            mc.level.playLocalSound(
                    payload.x(), payload.y(), payload.z(),
                    SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.AMBIENT,
                    0.35f, 0.55f, false
            );
        }
    }
}
