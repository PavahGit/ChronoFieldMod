package com.chronofield.client.render;

import com.chronofield.entity.ChronophageEntity;
import com.chronofield.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the Chronophage at true 1:1 Enderman scale (~2.9 blocks tall) with an emissive
 * overlay layer for its glowing chest hourglass core and wrist shackle runes.
 */
public class ChronophageRenderer extends MobRenderer<ChronophageEntity, ChronophageModel> {
    private static final ResourceLocation TEXTURE = ModRegistry.id("textures/entity/chronophage.png");
    private static final ResourceLocation EMISSIVE_TEXTURE = ModRegistry.id("textures/entity/chronophage_emissive.png");

    public ChronophageRenderer(EntityRendererProvider.Context context) {
        super(context, new ChronophageModel(context.bakeLayer(ChronophageModel.LAYER)), 0.65f);
        this.addLayer(new EyesLayer<>(this) {
            private static final RenderType EMISSIVE = RenderType.eyes(EMISSIVE_TEXTURE);

            @Override
            public RenderType renderType() {
                return EMISSIVE;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(ChronophageEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(ChronophageEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.isFrozenInStasis()) {
            if (!entity.clientHasCapturedFrozenPose) {
                if (entity.clientHasRenderedUnfrozen) {
                    entity.clientFrozenAge = entity.clientLastAge;
                    entity.clientFrozenWalkPos = entity.clientLastWalkPos;
                    entity.clientFrozenWalkSpeed = entity.clientLastWalkSpeed;
                    entity.clientFrozenSwing = entity.clientLastSwing;
                    entity.clientFrozenBodyRot = entity.clientLastBodyRot;
                    entity.clientFrozenHeadRot = entity.clientLastHeadRot;
                    entity.clientFrozenXRot = entity.clientLastXRot;
                } else {
                    entity.clientFrozenAge = entity.getFrozenAge();
                    entity.clientFrozenWalkPos = entity.getFrozenWalkPos();
                    entity.clientFrozenWalkSpeed = entity.getFrozenWalkSpeed();
                    entity.clientFrozenSwing = entity.getFrozenSwing();
                    entity.clientFrozenBodyRot = entity.yBodyRot;
                    entity.clientFrozenHeadRot = entity.yHeadRot;
                    entity.clientFrozenXRot = entity.getXRot();
                }
                entity.clientHasCapturedFrozenPose = true;
            }
            super.render(entity, entity.clientFrozenBodyRot, 0.0f, poseStack, buffer, packedLight);
            return;
        }

        entity.clientHasRenderedUnfrozen = true;
        entity.clientHasCapturedFrozenPose = false;
        entity.clientLastAge = entity.tickCount + partialTick;
        entity.clientLastWalkPos = entity.walkAnimation.position(partialTick);
        entity.clientLastWalkSpeed = entity.walkAnimation.speed(partialTick);
        entity.clientLastSwing = entity.getAttackAnim(partialTick);
        entity.clientLastBodyRot = entity.yBodyRot;
        entity.clientLastHeadRot = entity.yHeadRot;
        entity.clientLastXRot = entity.getXRot();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }
}
