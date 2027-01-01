package com.chronofield.item;

import com.chronofield.config.ChronoFieldConfig;
import com.chronofield.feature.ProjectileHistory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Recall Rod: reverses a flying or stuck projectile back along its recorded trajectory
 * so it can strike its original shooter. Projectiles only (never mobs).
 */
public class RecallRodItem extends Item {
    public RecallRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(Items.AMETHYST_SHARD) || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public int getEnchantmentValue() {
        return 12;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack chronofield$handStack = player.getItemInHand(hand);
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator()) return InteractionResultHolder.pass(chronofield$handStack);
        if (level.isClientSide()) return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());

        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.pass(chronofield$handStack);
        if (ProjectileHistory.tryRecall(serverPlayer)) {
            if (!serverPlayer.isCreative()) {
                stack.hurtAndBreak(1, serverPlayer, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                int cd = ChronoFieldConfig.get().recallRodCooldownTicks;
                if (cd > 0) serverPlayer.getCooldowns().addCooldown(stack.getItem(), cd);
            } else {
                serverPlayer.getCooldowns().addCooldown(stack.getItem(), 5);
            }
            return InteractionResultHolder.sidedSuccess(chronofield$handStack, level.isClientSide());
        }

        serverPlayer.displayClientMessage(Component.translatable("message.chronofield.recall_no_projectile"), true);
        return InteractionResultHolder.pass(chronofield$handStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.add(Component.translatable("tooltip.chronofield.recall_rod.desc1").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.add(Component.translatable("tooltip.chronofield.recall_rod.desc2").withStyle(ChatFormatting.GRAY));
    }
}
