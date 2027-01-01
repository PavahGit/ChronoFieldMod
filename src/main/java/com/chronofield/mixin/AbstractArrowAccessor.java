package com.chronofield.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractArrow.class)
public interface AbstractArrowAccessor {
    @Accessor("inGround")
    void chronofield$setInGround(boolean inGround);

    @Accessor("inGround")
    boolean chronofield$isInGround();

    @Accessor("baseDamage")
    double chronofield$getBaseDamage();
}
