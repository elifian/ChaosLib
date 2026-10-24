package dev.elifian.chaoslib.common.api.example.item;

import dev.elifian.chaoslib.common.api.example.entity.TridentProjectileExample;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
//#if MC >= 26.3
//$$ import net.minecraft.world.InteractionResult;
//#else
import net.minecraft.world.InteractionResultHolder;
//#endif
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
//#if MC >= 26.3
//$$ import net.minecraft.world.item.ItemUseAnimation;
//#else
import net.minecraft.world.item.UseAnim;
//#endif
import net.minecraft.world.level.Level;

/**
 * A throwable trident, the vanilla one minus riptide, whose projectile carries an oriented ChaosLib
 * hitbox instead of the axis-aligned box vanilla gives a thrown trident.
 */
public class TridentItemExample extends Item {
    private static final int THROW_THRESHOLD_TIME = 10;

    public TridentItemExample(Properties properties) {
        super(properties);
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ public ItemUseAnimation getUseAnimation(ItemStack stack) {
        //$$ return ItemUseAnimation.TRIDENT;
    //$$ }
//#else
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }
//#endif

//#if MC >= 1.21.1
    //$$ @Override
    //$$ public int getUseDuration(ItemStack stack, LivingEntity entity) {
        //$$ return 72000;
    //$$ }
//#else
    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ public InteractionResult use(Level level, Player player, InteractionHand hand) {
        //$$ ItemStack stack = player.getItemInHand(hand);
        //$$ if (stack.getDamageValue() >= stack.getMaxDamage() - 1) return InteractionResult.FAIL;
//$$
        //$$ player.startUsingItem(hand);
        //$$ return InteractionResult.CONSUME;
    //$$ }
//#else
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getDamageValue() >= stack.getMaxDamage() - 1) return InteractionResultHolder.fail(stack);

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        //$$ if (!(entity instanceof Player player)) return false;
//$$
        //$$ int usedTicks = this.getUseDurationTicks(stack, entity) - timeLeft;
        //$$ if (usedTicks < THROW_THRESHOLD_TIME) return false;
//#else
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;

        int usedTicks = this.getUseDurationTicks(stack, entity) - timeLeft;
        if (usedTicks < THROW_THRESHOLD_TIME) return;
//#endif

        if (!level.isClientSide()) {
            TridentProjectileExample trident = new TridentProjectileExample(level, player, stack);
            trident.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.5f, 1.0f);
            level.addFreshEntity(trident);
//#if MC >= 1.21.1
            //$$ level.playSound(null, trident, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
//#else
            level.playSound(null, trident, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0f, 1.0f);
//#endif

            if (!player.getAbilities().instabuild) player.getInventory().removeItem(stack);
        }

//#if MC >= 26.3
        //$$ player.awardStat(Stats.ITEM_USED.get(this));
        //$$ return true;
    //$$ }
//#else
        player.awardStat(Stats.ITEM_USED.get(this));
    }
//#endif

    private int getUseDurationTicks(ItemStack stack, LivingEntity entity) {
//#if MC >= 1.21.1
        //$$ return this.getUseDuration(stack, entity);
//#else
        return this.getUseDuration(stack);
//#endif
    }
}
