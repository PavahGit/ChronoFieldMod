package com.chronofield.client.render;

import com.chronofield.loop.EchoPhantomEntity;
import com.chronofield.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Renders an EchoPhantomEntity as a translucent emerald-cyan temporal hologram figure
 * with head, torso, animated limbs, and name label.
 */
public class EchoPhantomRenderer extends EntityRenderer<EchoPhantomEntity> {
    private static final ResourceLocation FALLBACK_TEXTURE = ModRegistry.id("textures/entity/chronophage.png");
    private static final int[][] LAYER_RGB = {
            {64, 235, 195},  // Emerald-Cyan Echo #1
            {80, 195, 255},  // Sky-Blue Echo #2
            {195, 125, 255}, // Violet Echo #3
            {255, 205, 85}   // Gold Echo #4
    };
    private static final int[] PARADOX_RGB = {240, 105, 205};
    private static final int[] GATE_RGB = {240, 240, 250};

    public EchoPhantomRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(EchoPhantomEntity entity) {
        return FALLBACK_TEXTURE;
    }

    @Override
    public void render(EchoPhantomEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float yRot = entity.getYRot();
        float xRot = entity.getXRot();
        boolean sneaking = entity.isShiftKeyDown();
        boolean swinging = entity.isEchoSwinging();
        double horiz = Math.hypot(entity.getX() - entity.xo, entity.getZ() - entity.zo);
        float walkSpeed = (float) Math.min(1.0, horiz * 4.5);
        int layerIndex = entity.getLayerIndex();
        boolean paradox = entity.isParadoxTwin();
        boolean gateGhost = entity.isGateGhost();
        boolean gliding = entity.hasPose(Pose.FALL_FLYING);
        float ageInTicks = entity.tickCount + partialTick;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yRot));
        if (sneaking) {
            poseStack.translate(0.0, -0.15, 0.0);
        }
        if (gliding) {
            poseStack.translate(0.0, 0.9, 0.0);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0f + xRot));
            poseStack.translate(0.0, -0.9, 0.0);
        }

        float pulse = 0.78f + 0.22f * (float) Math.sin(ageInTicks * 0.25f);
        int bodyAlpha = (int) (135 * pulse);
        int[] rgb = gateGhost ? GATE_RGB : paradox ? PARADOX_RGB : LAYER_RGB[Math.clamp(layerIndex - 1, 0, LAYER_RGB.length - 1)];
        int r = rgb[0], g = rgb[1], b = rgb[2];
        int hr = Math.min(255, r + 45), hg = Math.min(255, g + 35), hb = Math.min(255, b + 35);
        float stride = (float) Math.sin(ageInTicks * 0.65f) * 0.16f * walkSpeed;
        float armLift = swinging ? 0.25f : 0.0f;

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.debugQuads());
        PoseStack.Pose pose = poseStack.last();
        drawBox(pose, consumer, -0.22f, 0.0f, -0.11f + stride, -0.02f, 0.72f, 0.11f + stride, r, g, b, bodyAlpha);
        drawBox(pose, consumer, 0.02f, 0.0f, -0.11f - stride, 0.22f, 0.72f, 0.11f - stride, r, g, b, bodyAlpha);
        drawBox(pose, consumer, -0.24f, 0.72f, -0.12f, 0.24f, 1.38f, 0.12f, r, g, b, bodyAlpha + 20);
        drawBox(pose, consumer, -0.44f, 0.74f, -0.10f - stride * 0.8f, -0.24f, 1.36f, 0.10f - stride * 0.8f, r, g, b, bodyAlpha);
        drawBox(pose, consumer, 0.24f, 0.74f + armLift, -0.10f + stride * 0.8f, 0.44f, 1.36f + armLift, 0.10f + stride * 0.8f, r, g, b, bodyAlpha);
        drawBox(pose, consumer, -0.22f, 1.40f, -0.22f, 0.22f, 1.84f, 0.22f, hr, hg, hb, bodyAlpha + 40);

        ItemStack held = entity.getHeldItem();
        if (!held.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.34f, 0.82f + armLift, 0.14f + stride * 0.8f);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            poseStack.mulPose(Axis.XP.rotationDegrees(swinging ? -25.0f : 0.0f));
            poseStack.scale(0.85f, 0.85f, 0.85f);
            Minecraft.getInstance().getItemRenderer().renderStatic(
                    held, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, entity.level(), entity.getId()
            );
            poseStack.popPose();
        }

        poseStack.popPose();

        Component label = paradox
                ? Component.translatable("entity.chronofield.paradox_label", entity.getSourcePlayerName())
                : Component.translatable("entity.chronofield.echo_label", layerIndex, entity.getSourcePlayerName());
        Component status = entity.getStatus();
        Component nameTag = gateGhost ? status : status.getString().isEmpty()
                ? label
                : label.copy().append(Component.literal(" [").append(status).append("]").withStyle(ChatFormatting.YELLOW));
        if (!nameTag.getString().isEmpty() && this.shouldShowName(entity)) {
            this.renderNameTag(entity, nameTag, poseStack, bufferSource, packedLight, partialTick);
        }
    }

    @Override
    protected boolean shouldShowName(EchoPhantomEntity entity) {
        return true;
    }

    private static void drawBox(
            PoseStack.Pose pose, VertexConsumer c,
            float x0, float y0, float z0, float x1, float y1, float z1,
            int r, int g, int b, int a
    ) {
        quad(pose, c, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, a);
        quad(pose, c, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, b, a);
        quad(pose, c, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, a);
        quad(pose, c, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
        quad(pose, c, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);
        quad(pose, c, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, a);
    }

    private static void quad(
            PoseStack.Pose pose, VertexConsumer c,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a
    ) {
        c.addVertex(pose, x0, y0, z0).setColor(r, g, b, a);
        c.addVertex(pose, x1, y1, z1).setColor(r, g, b, a);
        c.addVertex(pose, x2, y2, z2).setColor(r, g, b, a);
        c.addVertex(pose, x3, y3, z3).setColor(r, g, b, a);
    }
}
