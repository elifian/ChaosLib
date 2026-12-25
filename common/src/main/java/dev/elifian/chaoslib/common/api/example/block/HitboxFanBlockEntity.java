package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBuilder;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A plain block entity with no ChaosLib model or renderer: the rod is the hub, and four blades turn above it at a
 * quarter turn per second, reaching 12 pixels into the neighbour cells. The blades collide, outline, take clicks and
 * stop arrows; the pose comes from the level's game time, so both sides agree without syncing anything.
 */
public class HitboxFanBlockEntity extends BlockEntity implements ChaosHitboxProvider<HitboxFanBlockEntity> {
    private static final float DEGREES_PER_TICK = 4.5f;
    private static final int BLADES = 4;

    public HitboxFanBlockEntity(BlockEntityType<HitboxFanBlockEntity> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void build(HitboxFanBlockEntity fan, ChaosHitboxBuilder hitboxes) {
        hitboxes.box("hub", 6, 0, 6, 10, 16, 10);
        float yaw = (float) (hitboxes.time() * DEGREES_PER_TICK);
        for (int blade = 0; blade < BLADES; blade++) {
            hitboxes.box("blade_" + blade, 7, 16, 8, 9, 17, 28).pivot(8, 16.5, 8).rotate(0, yaw + blade * 360.0f / BLADES, 0).roles(ChaosHitboxRole.COLLISION, ChaosHitboxRole.OUTLINE, ChaosHitboxRole.RAY, ChaosHitboxRole.PROJECTILE);
        }
    }

    @Override
    public double reach() {
        return 2.0d;
    }

    @Override
    public InteractionResult use(HitboxFanBlockEntity fan, ChaosHitbox part, Player player, InteractionHand hand, Vec3 location) {
        if (!player.level().isClientSide()) {
            ChaosLib.LOGGER.info("HitboxFanBlockEntity clicked part: {}", part.name());
//#if MC >= 26.3
            //$$ player.sendOverlayMessage(Component.literal("Fan part: " + part.name()));
//#else
            player.displayClientMessage(Component.literal("Fan part: " + part.name()), true);
//#endif
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void hit(HitboxFanBlockEntity fan, ChaosHitbox part, Entity attacker, Vec3 location) {
        ChaosLib.LOGGER.info("HitboxFanBlockEntity part {} hit by {}", part.name(), attacker.getName().getString());
    }
}
