package com.chronofield.mixin;

import com.chronofield.core.ChronoFieldManager;
import com.chronofield.core.HeldMotion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stasis and Rewind hold entities weightless and motionless. That is the field's doing, so the save
 * gets their real motion: otherwise they would stay floating for ever after a reload or chunk unload.
 */
@Mixin(Entity.class)
public abstract class EntitySaveMixin {
    @Inject(method = "saveWithoutId", at = @At("RETURN"))
    private void chronofield$saveRealMotion(CompoundTag output, CallbackInfoReturnable<CompoundTag> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) return;
        ChronoFieldManager manager = ChronoFieldManager.getIfPresent(level);
        if (manager == null) return;
        HeldMotion held = manager.heldMotion(self.getUUID());
        if (held == null) return;
        if (held.noGravity()) {
            output.putBoolean("NoGravity", true);
        } else {
            output.remove("NoGravity");
        }
        Vec3 v = held.velocity();
        ListTag motion = new ListTag();
        motion.add(DoubleTag.valueOf(v.x));
        motion.add(DoubleTag.valueOf(v.y));
        motion.add(DoubleTag.valueOf(v.z));
        output.put("Motion", motion);
    }
}
