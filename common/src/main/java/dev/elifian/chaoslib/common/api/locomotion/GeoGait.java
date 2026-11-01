package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Tuning of a {@link GeoWalkerEntity}. Distances are in blocks, speeds in blocks per tick and accelerations in blocks
 * per tick squared. The defaults suit legs about three blocks long; {@link #scaled(double)} adapts them to other sizes.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public final class GeoGait {
    /** Which legs may step together. */
    public enum Type {
        /** Diagonal legs step together; a leg waits until its neighbours are on the ground. */
        WALK,
        /** At speed the left and right leg of a pair step together, front pairs leading. */
        GALLOP
    }

    private Type type;
    private GeoGaitPattern pattern;
    private double maxSpeed;
    private double moveAcceleration;
    private double rotateAcceleration;
    private double rotationalDrag;
    private double legMoveSpeed;
    private double legLiftHeight;
    private double stationaryBodyHeight;
    private double movingBodyHeight;
    private double stationaryTriggerRadius;
    private double movingTriggerRadius;
    private double comfortRadius;
    private double maxBodyDistanceFromGround;
    private double gravity;
    private double airDrag;
    private double bounce;
    private double bodyHeightCorrectionAcceleration;
    private double bodyHeightCorrectionFactor;
    private boolean scanAlternativeGround;
    private double scanHeightBias;
    private double lookAheadFraction;
    private double groundDrag;
    private int samePairCooldown;
    private int crossPairCooldown;
    private boolean grip;
    private double gripAcceleration;
    private double topplingAcceleration;
    private double uncomfortableSpeedMultiplier;
    private double pitchLeewayRadians;
    private double preferredRotationLerp;
    private double rotationLerp;

    private GeoGait(Type type, double walkSpeed) {
        this.type = type;
        this.pattern = GeoGaitPattern.pairs();
        this.maxSpeed = walkSpeed;
        this.moveAcceleration = 0.15d / 4.0d;
        this.rotateAcceleration = 0.15d / 4.0d;
        this.rotationalDrag = 0.2d;
        this.legMoveSpeed = walkSpeed * 2.5d;
        this.legLiftHeight = 0.35d;
        this.stationaryBodyHeight = 1.1d;
        this.movingBodyHeight = 1.1d;
        this.stationaryTriggerRadius = 0.25d;
        this.movingTriggerRadius = 0.8d;
        this.comfortRadius = 1.2d;
        this.maxBodyDistanceFromGround = 0.25d;
        this.gravity = 0.08d;
        this.airDrag = 0.02d;
        this.bounce = 0.5d;
        this.bodyHeightCorrectionAcceleration = this.gravity * 4.0d;
        this.bodyHeightCorrectionFactor = 0.25d;
        this.scanAlternativeGround = true;
        this.scanHeightBias = 0.5d;
        this.lookAheadFraction = 0.6d;
        this.groundDrag = 0.2d;
        this.samePairCooldown = 1;
        this.crossPairCooldown = 1;
        this.grip = false;
        this.gripAcceleration = this.gravity * 4.0d;
        this.topplingAcceleration = this.gravity / 4.0d;
        this.uncomfortableSpeedMultiplier = 0.0d;
        this.pitchLeewayRadians = Math.toRadians(10.0d);
        this.preferredRotationLerp = 0.8d;
        this.rotationLerp = 0.3d;
    }

    private GeoGait(GeoGait other) {
        this.type = other.type;
        this.pattern = other.pattern;
        this.maxSpeed = other.maxSpeed;
        this.moveAcceleration = other.moveAcceleration;
        this.rotateAcceleration = other.rotateAcceleration;
        this.rotationalDrag = other.rotationalDrag;
        this.legMoveSpeed = other.legMoveSpeed;
        this.legLiftHeight = other.legLiftHeight;
        this.stationaryBodyHeight = other.stationaryBodyHeight;
        this.movingBodyHeight = other.movingBodyHeight;
        this.stationaryTriggerRadius = other.stationaryTriggerRadius;
        this.movingTriggerRadius = other.movingTriggerRadius;
        this.comfortRadius = other.comfortRadius;
        this.maxBodyDistanceFromGround = other.maxBodyDistanceFromGround;
        this.gravity = other.gravity;
        this.airDrag = other.airDrag;
        this.bounce = other.bounce;
        this.bodyHeightCorrectionAcceleration = other.bodyHeightCorrectionAcceleration;
        this.bodyHeightCorrectionFactor = other.bodyHeightCorrectionFactor;
        this.scanAlternativeGround = other.scanAlternativeGround;
        this.scanHeightBias = other.scanHeightBias;
        this.lookAheadFraction = other.lookAheadFraction;
        this.groundDrag = other.groundDrag;
        this.samePairCooldown = other.samePairCooldown;
        this.crossPairCooldown = other.crossPairCooldown;
        this.grip = other.grip;
        this.gripAcceleration = other.gripAcceleration;
        this.topplingAcceleration = other.topplingAcceleration;
        this.uncomfortableSpeedMultiplier = other.uncomfortableSpeedMultiplier;
        this.pitchLeewayRadians = other.pitchLeewayRadians;
        this.preferredRotationLerp = other.preferredRotationLerp;
        this.rotationLerp = other.rotationLerp;
    }

    public static GeoGait walk() {
        return new GeoGait(Type.WALK, 0.15d);
    }

    public static GeoGait gallop() {
        GeoGait gait = new GeoGait(Type.GALLOP, 0.4d);
        gait.movingBodyHeight = 1.6d;
        gait.legMoveSpeed = 0.5d;
        gait.rotateAcceleration = 0.25d / 4.0d;
        gait.uncomfortableSpeedMultiplier = 0.6d;
        gait.samePairCooldown = 2;
        gait.crossPairCooldown = 4;
        return gait;
    }

    /** Scales every distance and speed, for legs scale times as long as the defaults expect. */
    public GeoGait scaled(double scale) {
        GeoGait gait = new GeoGait(this);
        gait.stationaryBodyHeight *= scale;
        gait.movingBodyHeight *= scale;
        gait.stationaryTriggerRadius *= scale;
        gait.movingTriggerRadius *= scale;
        gait.maxBodyDistanceFromGround *= scale;
        gait.maxSpeed *= scale;
        gait.moveAcceleration *= scale;
        gait.legMoveSpeed *= scale;
        gait.legLiftHeight *= scale;
        gait.comfortRadius *= scale;
        gait.scanHeightBias *= scale;
        return gait;
    }

    /** Leg topology; defaults to {@link GeoGaitPattern#pairs()}. */
    public GeoGait withPattern(GeoGaitPattern pattern) {
        if (pattern == null) throw new IllegalArgumentException("Gait pattern cannot be null");
        GeoGait gait = new GeoGait(this);
        gait.pattern = pattern;
        return gait;
    }

    /** Lets the walker cling to walls and ceilings: it scans for ground under its own body instead of straight down. */
    public GeoGait withGrip(boolean grip) {
        GeoGait gait = new GeoGait(this);
        gait.grip = grip;
        return gait;
    }

    public GeoGait withMaxSpeed(double maxSpeed) {
        GeoGait gait = new GeoGait(this);
        gait.maxSpeed = maxSpeed;
        return gait;
    }

    /** Height of the pelvis above the feet while standing and at full speed. */
    public GeoGait withBodyHeight(double stationary, double moving) {
        GeoGait gait = new GeoGait(this);
        gait.stationaryBodyHeight = stationary;
        gait.movingBodyHeight = moving;
        return gait;
    }

    /** How far a foot may drift from its rest point before it steps, while standing and at full speed. */
    public GeoGait withTriggerRadius(double stationary, double moving) {
        GeoGait gait = new GeoGait(this);
        gait.stationaryTriggerRadius = stationary;
        gait.movingTriggerRadius = moving;
        return gait;
    }

    /** Farthest a foot may be from its rest point before the walker slows down and the foot is placed anew. */
    public GeoGait withComfortRadius(double comfortRadius) {
        GeoGait gait = new GeoGait(this);
        gait.comfortRadius = comfortRadius;
        return gait;
    }

    public GeoGait withLegLift(double legLiftHeight) {
        GeoGait gait = new GeoGait(this);
        gait.legLiftHeight = legLiftHeight;
        return gait;
    }

    public GeoGait withLegMoveSpeed(double legMoveSpeed) {
        GeoGait gait = new GeoGait(this);
        gait.legMoveSpeed = legMoveSpeed;
        return gait;
    }

    public Type type() {
        return this.type;
    }

    public GeoGaitPattern pattern() {
        return this.pattern;
    }

    public double maxSpeed() {
        return this.maxSpeed;
    }

    public double moveAcceleration() {
        return this.moveAcceleration;
    }

    public double rotateAcceleration() {
        return this.rotateAcceleration;
    }

    public double rotationalDrag() {
        return this.rotationalDrag;
    }

    public double legMoveSpeed() {
        return this.legMoveSpeed;
    }

    public double legLiftHeight() {
        return this.legLiftHeight;
    }

    public double stationaryBodyHeight() {
        return this.stationaryBodyHeight;
    }

    public double movingBodyHeight() {
        return this.movingBodyHeight;
    }

    public double stationaryTriggerRadius() {
        return this.stationaryTriggerRadius;
    }

    public double movingTriggerRadius() {
        return this.movingTriggerRadius;
    }

    public double comfortRadius() {
        return this.comfortRadius;
    }

    public double maxBodyDistanceFromGround() {
        return this.maxBodyDistanceFromGround;
    }

    public double gravity() {
        return this.gravity;
    }

    public double airDrag() {
        return this.airDrag;
    }

    public double bounce() {
        return this.bounce;
    }

    public double bodyHeightCorrectionAcceleration() {
        return this.bodyHeightCorrectionAcceleration;
    }

    public double bodyHeightCorrectionFactor() {
        return this.bodyHeightCorrectionFactor;
    }

    public boolean scanAlternativeGround() {
        return this.scanAlternativeGround;
    }

    public double scanHeightBias() {
        return this.scanHeightBias;
    }

    public double lookAheadFraction() {
        return this.lookAheadFraction;
    }

    public double groundDrag() {
        return this.groundDrag;
    }

    public int samePairCooldown() {
        return this.samePairCooldown;
    }

    public int crossPairCooldown() {
        return this.crossPairCooldown;
    }

    public boolean grip() {
        return this.grip;
    }

    public double gripAcceleration() {
        return this.gripAcceleration;
    }

    public double topplingAcceleration() {
        return this.topplingAcceleration;
    }

    public double uncomfortableSpeedMultiplier() {
        return this.uncomfortableSpeedMultiplier;
    }

    public double pitchLeewayRadians() {
        return this.pitchLeewayRadians;
    }

    public double preferredRotationLerp() {
        return this.preferredRotationLerp;
    }

    public double rotationLerp() {
        return this.rotationLerp;
    }
}
