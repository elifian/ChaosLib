package dev.elifian.chaoslib.common.tick;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public interface ChaosTickSpreadPolicy {
    ChaosTickSpreadPolicy NONE = new ChaosTickSpreadPolicy() {
        @Override
        public boolean isLibraryEntity(Entity entity) {
            return false;
        }

        @Override
        public boolean ticksWithGame(Entity entity, Player player) {
            return false;
        }
    };

    boolean isLibraryEntity(Entity entity);

    boolean ticksWithGame(Entity entity, Player player);
}
