package com.chronofield.mixin;

import com.chronofield.core.ChronoFieldTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    /** Marks everything a player drops (thrown, or spilled on death). */
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("RETURN"))
    private void chronofield$tagPlayerDrop(ItemStack stack, boolean randomly, boolean includeThrowerName, CallbackInfoReturnable<ItemEntity> cir) {
        if (cir.getReturnValue() != null) {
            cir.getReturnValue().addTag(ChronoFieldTags.PLAYER_DROP);
        }
    }
}
