package dev.elifian.chaoslib.common.tick;

import dev.elifian.chaoslib.common.api.tick.ChaosTickSpreading;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Consumer;

public final class ChaosClientTickSpreader {
    private static final float PHASE_SCALE = 1.0f / (1 << 24);
    private static final float FRAME_STEP_SMOOTHING = 0.1f;
    private static final float MAX_FRAME_STEP = 0.25f;
    private static final Comparator<Entity> BY_DUE_PHASE = Comparator.comparingDouble(ChaosClientTickSpreader::duePhase);
    private static final ArrayList<Entity> PENDING = new ArrayList<>();
    private static ChaosTickSpreadPolicy policy = ChaosTickSpreadPolicy.NONE;
    private static ClientLevel pendingLevel;
    private static Consumer<Entity> ticker;
    private static int nextPending;
    private static boolean isRunningPending;
    private static boolean isTickFrame;
    private static float frameStep;
    private static float dueFrameStep;
    private static float tickPartialTick;

    private ChaosClientTickSpreader() {
    }

    public static void setPolicy(ChaosTickSpreadPolicy spreadPolicy) {
        policy = spreadPolicy;
    }

    public static void beginTick(ClientLevel level) {
        isTickFrame = true;
        tickPartialTick = partialTick(Minecraft.getInstance());
        if (pendingLevel == level) {
            runPending(level, Float.POSITIVE_INFINITY, tickPartialTick);
        }
        PENDING.clear();
        nextPending = 0;
        if (pendingLevel != level) {
            pendingLevel = level;
            ticker = level::tickNonPassenger;
        }
    }

    public static boolean defer(Entity entity) {
        if (isRunningPending) {
            return false;
        }
        if (!spreads(entity)) {
            ((ChaosTickSpreadEntity) entity).chaoslib$setTickPhase(-1.0f);
            return false;
        }
        PENDING.add(entity);
        return true;
    }

    public static void endTick() {
        dueFrameStep = frameStep;
        PENDING.sort(BY_DUE_PHASE);
    }

    public static void runDue() {
        Minecraft client = Minecraft.getInstance();
        if (client.level != pendingLevel) {
            PENDING.clear();
            pendingLevel = null;
            ticker = null;
            isTickFrame = false;
            return;
        }
        if (client.level == null) {
            return;
        }
        frameStep += (Math.min(frameTickStep(client), MAX_FRAME_STEP) - frameStep) * FRAME_STEP_SMOOTHING;
        if (isTickFrame) {
            isTickFrame = false;
        } else if (nextPending < PENDING.size()) {
            float partialTick = partialTick(client);
            runPending(client.level, partialTick + dueFrameStep, partialTick);
        }
    }

    private static void runPending(ClientLevel level, float dueBefore, float partialTick) {
        isRunningPending = true;
        try {
            while (nextPending < PENDING.size()) {
                Entity entity = PENDING.get(nextPending);
                if (duePhase(entity) > dueBefore) {
                    break;
                }
                nextPending++;
                if (isTickable(level, entity)) {
                    ((ChaosTickSpreadEntity) entity).chaoslib$setTickPhase(partialTick);
                    level.guardEntityTick(ticker, entity);
                }
            }
        } finally {
            isRunningPending = false;
        }
    }

    private static float duePhase(Entity entity) {
        float phase = ((entity.getId() * 0x9E3779B9) >>> 8) * PHASE_SCALE;
        float compressed = dueFrameStep + phase * (1.0f - 2.0f * dueFrameStep);
        float lastTick = ((ChaosTickSpreadEntity) entity).chaoslib$tickPhase();
        if (lastTick < 0.0f || lastTick == tickPartialTick) {
            return compressed;
        }
        return Math.min(compressed, lastTick + dueFrameStep);
    }

    private static float partialTick(Minecraft client) {
//#if MC >= 1.21.1
        return client.getTimer().getGameTimeDeltaPartialTick(false);
//#else
        //$$ return client.getFrameTime();
//#endif
    }

    private static float frameTickStep(Minecraft client) {
//#if MC >= 1.21.1
        return client.getTimer().getGameTimeDeltaTicks();
//#else
        //$$ return client.getDeltaFrameTime();
//#endif
    }

    private static boolean isTickable(ClientLevel level, Entity entity) {
        if (entity.isRemoved() || entity.isPassenger() || entity.level() != level) {
            return false;
        }
//#if MC >= 1.21.1
        return !level.tickRateManager().isEntityFrozen(entity);
//#else
        //$$ return true;
//#endif
    }

    private static boolean spreads(Entity entity) {
        if (ChaosTickSpreading.isExcluded(entity.getType()) || entity.isControlledByLocalInstance() || !ChaosTickSpreading.spreadsAllEntities() && !policy.isLibraryEntity(entity)) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        Player player = client.player;
        return player != null && entity != client.getCameraEntity() && !entity.hasIndirectPassenger(player) && !policy.ticksWithGame(entity, player);
    }
}
