package dev.elifian.chaoslib.api.example.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Flight plan of a soaring animal: climb out after take-off, then hold one cruise altitude through long
 * banking arcs, and finally glide down to land after a while in the air.
 * <p>
 * Altitude is a held target corrected by a gentle slope rather than a repeating up-down cycle, so the
 * dragon crosses the sky in long straight passes instead of bobbing.
 */
public class DragonCruiseGoal extends Goal {
    private static final double LEG_LENGTH = 40.0d;
    private static final double ARRIVAL_DISTANCE = 12.0d;
    private static final double MAX_APPROACH_SLOPE = 0.22d;
    private static final double MIN_CRUISE_ALTITUDE = 16.0d;
    private static final double MAX_CRUISE_ALTITUDE = 40.0d;
    private static final double LANDING_ALTITUDE = 1.5d;
    private static final double TURN_RATE_DEGREES = 1.1d;
    private static final int MIN_IN_AIR_TICKS = 700;
    private static final int IN_AIR_JITTER_TICKS = 500;
    private static final int MIN_TURN_HOLD_TICKS = 160;
    private static final int TURN_HOLD_JITTER_TICKS = 240;
    private static final int MIN_ALTITUDE_HOLD_TICKS = 500;
    private static final int ALTITUDE_HOLD_JITTER_TICKS = 500;
    private static final double ALTITUDE_STEP = 8.0d;

    private final DragonMobExample dragon;
    private double heading;
    private double turnDirection = 1.0d;
    private double cruiseAltitude;
    private Vec3 waypoint = Vec3.ZERO;
    private int inAirTicks;
    private int turnHoldTicks;
    private int altitudeHoldTicks;
    private boolean landing;

    public DragonCruiseGoal(DragonMobExample dragon) {
        this.dragon = dragon;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.dragon.isAirborne();
    }

    @Override
    public boolean canContinueToUse() {
        return this.dragon.isAirborne();
    }

    @Override
    public void start() {
        this.heading = Math.toRadians(this.dragon.getYRot());
        this.turnDirection = this.dragon.getRandom().nextBoolean() ? 1.0d : -1.0d;
        this.cruiseAltitude = Mth.lerp(this.dragon.getRandom().nextDouble(), MIN_CRUISE_ALTITUDE, MAX_CRUISE_ALTITUDE);
        this.turnHoldTicks = this.rollTurnHold();
        this.altitudeHoldTicks = this.rollAltitudeHold();
        this.inAirTicks = 0;
        this.landing = false;
        this.waypoint = this.nextWaypoint();
    }

    @Override
    public void stop() {
        this.landing = false;
        this.inAirTicks = 0;
    }

    @Override
    public void tick() {
        this.inAirTicks++;
        this.updateTurn();
        this.updateAltitude();

        if (this.dragon.position().distanceTo(this.waypoint) < ARRIVAL_DISTANCE) {
            this.waypoint = this.nextWaypoint();
        } else {
            this.waypoint = this.steerWaypoint();
        }

        this.dragon.getMoveControl().setWantedPosition(this.waypoint.x, this.waypoint.y, this.waypoint.z, 1.0d);
    }

    private void updateTurn() {
        if (--this.turnHoldTicks > 0) {
            return;
        }

        this.turnHoldTicks = this.rollTurnHold();
        this.turnDirection = this.dragon.getRandom().nextInt(3) == 0 ? -this.turnDirection : this.turnDirection;
    }

    private void updateAltitude() {
        if (this.landing) {
            return;
        }

        if (this.inAirTicks > MIN_IN_AIR_TICKS + this.dragon.getRandom().nextInt(IN_AIR_JITTER_TICKS)) {
            this.landing = true;
            return;
        }

        if (--this.altitudeHoldTicks > 0) {
            return;
        }

        this.altitudeHoldTicks = this.rollAltitudeHold();
        double step = (this.dragon.getRandom().nextDouble() * 2.0d - 1.0d) * ALTITUDE_STEP;
        this.cruiseAltitude = Mth.clamp(this.cruiseAltitude + step, MIN_CRUISE_ALTITUDE, MAX_CRUISE_ALTITUDE);
    }

    private Vec3 nextWaypoint() {
        this.heading += Math.toRadians(TURN_RATE_DEGREES * this.turnDirection * ARRIVAL_DISTANCE);
        return this.steerWaypoint();
    }

    private Vec3 steerWaypoint() {
        this.heading += Math.toRadians(TURN_RATE_DEGREES * this.turnDirection);
        Vec3 position = this.dragon.position();
        double x = position.x - Math.sin(this.heading) * LEG_LENGTH;
        double z = position.z + Math.cos(this.heading) * LEG_LENGTH;
        double ground = this.groundHeight(x, z);
        double wanted = ground + (this.landing ? LANDING_ALTITUDE : this.cruiseAltitude);
        double reachable = Mth.clamp(wanted, position.y - MAX_APPROACH_SLOPE * LEG_LENGTH,
                position.y + MAX_APPROACH_SLOPE * LEG_LENGTH);
        return new Vec3(x, reachable, z);
    }

    private int rollTurnHold() {
        return MIN_TURN_HOLD_TICKS + this.dragon.getRandom().nextInt(TURN_HOLD_JITTER_TICKS);
    }

    private int rollAltitudeHold() {
        return MIN_ALTITUDE_HOLD_TICKS + this.dragon.getRandom().nextInt(ALTITUDE_HOLD_JITTER_TICKS);
    }

    private double groundHeight(double x, double z) {
        BlockPos column = BlockPos.containing(x, this.dragon.getY(), z);
        return this.dragon.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).getY();
    }
}
