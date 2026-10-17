package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoGait;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerSteering;
import dev.elifian.chaoslib.common.locomotion.GeoWalkerHost.Hit;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4d;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector2d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;

final class GeoWalkerSimulation implements GeoWalkerSteering {
    private static final Vector3dc UP = new Vector3d(0.0d, 1.0d, 0.0d);
    private static final Vector3dc FORWARD = new Vector3d(0.0d, 0.0d, 1.0d);
    private static final double SCAN_START = 1.6d;
    private static final double SCAN_LENGTH = 2.5d;
    private static final double ALTERNATIVE_MARGIN = 2.0d / 16.0d;
    private static final double PREFERRED_MIN_HEIGHT = -0.24d;
    private static final double PREFERRED_MAX_HEIGHT = 1.5d;
    private static final double BODY_RADIUS = 0.3d;
    private static final double AIRBORNE_RIGHTING = 0.15d;
    private static final double SURFACE_ALIGNMENT = 0.25d;
    private static final double MAX_ALIGNMENT_STEP = Math.toRadians(8.0d);
    private static final Vector3dc[] REACH_DIRECTIONS = sphere(48);
    private static final double TARGET_REACH = 0.85d;
    private static final double PENETRATION_PROBE = 0.02d;
    private static final double SWEEP_MIN_REACH = 0.5d;
    private static final double FOLD_MARGIN = 0.05d;
    private static final double RETARGET_DISTANCE = 0.15d;
    private static final int PUSH_OUT_ATTEMPTS = 4;
    private static final double PUSH_OUT_MARGIN = 0.01d;
    private static final Vector3dc NO_NORMAL = new Vector3d();
    private static final double UNCOMFORTABLE_REACH = 0.9d;
    private static final double TETHER_REACH = 0.95d;
    private static final double MAX_UPRIGHT_TILT = Math.toRadians(60.0d);

    private final GeoWalkerHost host;
    final Vector3d position = new Vector3d();
    final Quaterniond orientation = new Quaterniond();
    private final Vector3d velocity = new Vector3d();
    private final Quaterniond preferredOrientation = new Quaterniond();
    private final Vector3d rotationalVelocity = new Vector3d();
    private Leg[] legs = new Leg[0];
    private int[] updateOrder = new int[0];
    private GeoGait gait;
    private boolean placed;
    private boolean onGround;
    private boolean walking;
    private boolean rotatingYaw;
    private @Nullable Vector3d walkVelocity;
    private @Nullable Vector3d faceDirection;

    GeoWalkerSimulation(GeoWalkerHost host) {
        this.host = host;
        this.gait = host.gait();
    }

    void bind(Vector3dc[] restPositions, Vector3dc[] hips, double[] reach, double[] fold) {
        Leg[] bound = new Leg[restPositions.length];
        for (int i = 0; i < bound.length; i++) {
            bound[i] = new Leg(i, restPositions[i], hips[i], reach[i], fold[i]);
        }
        this.legs = bound;
        this.updateOrder = walkOrder(bound.length);
        this.placed = false;
    }

    boolean isBound() {
        return this.legs.length > 0;
    }

    int legCount() {
        return this.legs.length;
    }

    Vector3dc foot(int leg) {
        return this.legs[leg].endEffector;
    }

    Vector3d hip(int leg, Vector3d out) {
        return out.set(this.legs[leg].hip).rotate(this.orientation).add(this.position);
    }

    double reach(int leg) {
        return this.legs[leg].reach;
    }

    boolean isPlaced() {
        return this.placed;
    }

    void place(Vector3dc position, double yaw) {
        this.position.set(position);
        this.orientation.rotationY(yaw);
        this.preferredOrientation.set(this.orientation);
        this.velocity.zero();
        this.rotationalVelocity.zero();
        this.gait = this.host.gait();
        for (Leg leg : this.legs) {
            leg.place();
        }
        this.placed = true;
    }

    void shift(Vector3dc offset) {
        this.position.add(offset);
        for (Leg leg : this.legs) {
            leg.endEffector.add(offset);
            leg.stepStart.add(offset);
        }
    }

    void tick() {
        if (this.legs.length == 0 || !this.placed) {
            return;
        }
        this.gait = this.host.gait();
        this.walkVelocity = null;
        this.faceDirection = null;
        this.host.steer(this);
        this.update();
        this.walkAt(this.walkVelocity != null ? this.walkVelocity : new Vector3d());
        this.rotateTowards(this.faceDirection != null ? this.faceDirection : FORWARD.rotate(this.preferredOrientation, new Vector3d()));
    }

    @Override
    public Vec3 position() {
        return new Vec3(this.position.x, this.position.y, this.position.z);
    }

    @Override
    public Vec3 up() {
        Vector3d up = UP.rotate(this.preferredOrientation, new Vector3d());
        return new Vec3(up.x, up.y, up.z);
    }

    @Override
    public Vec3 forward() {
        Vector3d forward = this.forwardDirection();
        return new Vec3(forward.x, forward.y, forward.z);
    }

    @Override
    public boolean isGrounded() {
        return this.onGround || this.anyGrounded();
    }

    @Override
    public void walk(Vec3 velocity) {
        this.walkVelocity = new Vector3d(velocity.x, velocity.y, velocity.z);
    }

    @Override
    public void face(Vec3 direction) {
        this.faceDirection = new Vector3d(direction.x, direction.y, direction.z);
    }

    private boolean anyGrounded() {
        for (Leg leg : this.legs) {
            if (leg.isGrounded()) {
                return true;
            }
        }
        return false;
    }

    private Vector3d forwardDirection() {
        return FORWARD.rotate(this.orientation, new Vector3d());
    }

    private Quaterniondc scanOrientation() {
        return this.gait.grip() ? this.preferredOrientation : horizontal(this.orientation);
    }

    private double speedFraction() {
        return this.rotatingYaw ? 1.0d : Math.min(1.0d, this.velocity.length() / this.gait.maxSpeed());
    }

    private double bodyHeight() {
        return lerp(this.gait.stationaryBodyHeight(), this.gait.movingBodyHeight(), this.speedFraction());
    }

    private double triggerRadius() {
        return lerp(this.gait.stationaryTriggerRadius(), this.gait.movingTriggerRadius(), this.speedFraction());
    }

    private void update() {
        this.updatePreferredAngles();
        Vector3d upAxis = UP.rotate(this.preferredOrientation, new Vector3d());
        int grounded = 0;
        for (Leg leg : this.legs) {
            if (leg.isGrounded()) {
                grounded++;
            }
        }
        double groundedFraction = (double) grounded / this.legs.length;
        Vector3d acceleration = new Vector3d(0.0d, -this.gait.gravity(), 0.0d);

        double angularSpeed = this.rotationalVelocity.length();
        if (angularSpeed > 1.0e-8d) {
            this.orientation.premul(new Quaterniond().rotationAxis(angularSpeed, this.rotationalVelocity.x / angularSpeed, this.rotationalVelocity.y / angularSpeed, this.rotationalVelocity.z / angularSpeed)).normalize();
        }

        if (this.gait.grip() && grounded > 0) {
            Vector3d bodyUp = UP.rotate(this.orientation, new Vector3d());
            Quaterniond align = new Quaterniond().rotationTo(bodyUp, upAxis);
            double angle = bodyUp.angle(upAxis);
            double fraction = angle < 1.0e-6d ? 1.0d : Math.min(SURFACE_ALIGNMENT, MAX_ALIGNMENT_STEP / angle);
            this.orientation.premul(new Quaterniond().slerp(align, fraction)).normalize();
        }

        Contact contact = this.contact();
        if (contact != null && !contact.stable) {
            Vector3d lever = new Vector3d(contact.centreOfMass).sub(contact.centreOfPressure);
            Vector3d horizontalLever = new Vector3d(lever.x, 0.0d, lever.z);
            double overhang = horizontalLever.length();
            if (overhang > 1.0e-6d) {
                Vector3d axis = horizontalLever.cross(0.0d, -1.0d, 0.0d, new Vector3d()).normalize();
                this.rotationalVelocity.fma(this.gait.topplingAcceleration() * overhang, axis);
            }
        }

        if (contact != null) {
            Vector3d preferredPosition = this.preferredPosition();
            Vector3d normal = new Vector3d(contact.supportAxis).normalize();
            double gripLimit = this.gait.grip() ? this.gait.gripAcceleration() * groundedFraction : 0.0d;
            Vector3d gravity = new Vector3d(0.0d, -this.gait.gravity(), 0.0d);
            double gravityIntoSurface = gravity.dot(normal);
            Vector3d gravityTangent = new Vector3d(gravity).fma(-gravityIntoSurface, normal);

            double heightError = new Vector3d(preferredPosition).sub(this.position).dot(normal);
            double heightRate = this.velocity.dot(normal);
            double springLimit = this.gait.bodyHeightCorrectionAcceleration() * groundedFraction;
            double heightSpring = Math.max(-springLimit, Math.min(springLimit, heightError - heightRate));

            double support = Math.max(0.0d, -gravityIntoSurface * groundedFraction + heightSpring);
            double adhesionForce = (gravityIntoSurface < 0.0d ? 0.0d : Math.min(0.0d, heightSpring)) - Math.max(0.0d, gravityIntoSurface);
            double adhesion = Math.max(-gripLimit, Math.min(0.0d, adhesionForce));

            Vector3d traction = gravityTangent.negate();
            if (traction.lengthSquared() > gripLimit * gripLimit) {
                traction.normalize(gripLimit);
            }
            acceleration.fma(support + adhesion, normal).add(traction);
        }

        this.velocity.add(acceleration);
        if (!this.walking) {
            scaleTangential(this.velocity, upAxis, 1.0d - this.gait.groundDrag() * groundedFraction);
        }
        if (this.onGround) {
            scaleTangential(this.velocity, upAxis, 0.5d);
        }
        this.velocity.mul(1.0d - this.gait.airDrag());

        this.rotationalVelocity.mul(1.0d - this.gait.rotationalDrag() * groundedFraction);
        if (this.onGround) {
            this.rotationalVelocity.mul(0.5d);
        }

        this.tether();
        Vector3d previous = new Vector3d(this.position);
        this.position.add(this.velocity);
        this.blockMotion(previous);
        this.keepClearance(upAxis);

        Vector3d down = new Vector3d(0.0d, -1.0d, 0.0d).rotate(this.scanOrientation());
        Collision collision = this.resolveCollision(this.position, new Vector3d(down).mul(this.velocity.dot(down)));
        if (collision != null) {
            this.onGround = true;
            this.position.set(collision.position);
            double intoSurface = this.velocity.dot(collision.normal);
            if (intoSurface < 0.0d) {
                this.velocity.fma(-intoSurface * (1.0d + this.gait.bounce()), collision.normal);
            }
        } else {
            this.onGround = this.raycast(this.position, down, 0.001d) != null;
        }

        for (int index : this.updateOrder) {
            this.legs[index].updateMemo();
        }
        for (int index : this.updateOrder) {
            this.legs[index].update();
        }
        this.updatePreferredAngles();
    }

    private void blockMotion(Vector3d previous) {
        Vector3d motion = new Vector3d(this.position).sub(previous);
        double distance = motion.length();
        if (distance < 1.0e-6d) {
            return;
        }
        motion.div(distance);
        Hit hit = this.raycast(previous, motion, distance + BODY_RADIUS);
        if (hit == null || hit.inside()) {
            return;
        }
        this.position.set(hit.position()).fma(-BODY_RADIUS, motion);
        double into = this.velocity.dot(hit.normal());
        if (into < 0.0d) {
            this.velocity.fma(-into, hit.normal());
        }
    }

    private void keepClearance(Vector3dc up) {
        Vector3d hip = new Vector3d();
        for (int attempt = 0; attempt < PUSH_OUT_ATTEMPTS && this.pushOut(hip); attempt++) {
        }
        Vector3d down = new Vector3d(up).negate();
        Hit hit = this.raycast(this.position, down, BODY_RADIUS);
        if (hit == null || hit.inside()) {
            return;
        }
        this.position.set(hit.position()).fma(BODY_RADIUS, up);
        double into = this.velocity.dot(down);
        if (into > 0.0d) {
            this.velocity.fma(-into, down);
        }
    }

    private void tether() {
        Vector3d hip = new Vector3d();
        for (int i = 0; i < this.legs.length; i++) {
            Leg leg = this.legs[i];
            if (!leg.isGrounded()) {
                continue;
            }
            Vector3d away = this.hip(i, hip).add(this.velocity).sub(leg.endEffector);
            double distance = away.length();
            if (distance > leg.reach * TETHER_REACH) {
                away.div(distance);
                double outward = this.velocity.dot(away);
                if (outward > 0.0d) {
                    this.velocity.fma(-outward, away);
                }
            }
        }
    }

    private boolean pushOut(Vector3d hip) {
        if (this.escape(this.position)) {
            return true;
        }
        for (int i = 0; i < this.legs.length; i++) {
            if (this.escape(this.hip(i, hip))) {
                return true;
            }
        }
        return false;
    }

    private boolean escape(Vector3dc point) {
        Vector3d exit = this.exit(point, null);
        if (exit == null) {
            return false;
        }
        this.position.add(exit);
        exit.normalize();
        double into = this.velocity.dot(exit);
        if (into < 0.0d) {
            this.velocity.fma(-into, exit);
        }
        return true;
    }

    private @Nullable Vector3d exit(Vector3dc point, @Nullable Vector3dc toward) {
        if (!this.host.isSolid(point)) {
            return null;
        }
        Vector3d best = null;
        double bestDistance = Double.MAX_VALUE;
        Vector3d probe = new Vector3d();
        for (int axis = 0; axis < 3; axis++) {
            double coordinate = point.get(axis);
            double cell = Math.floor(coordinate);
            for (int sign = -1; sign <= 1; sign += 2) {
                double distance = (sign > 0 ? cell + 1.0d - coordinate : coordinate - cell) + PUSH_OUT_MARGIN;
                probe.set(point).setComponent(axis, coordinate + sign * distance);
                boolean facing = toward == null || (toward.get(axis) - coordinate) * sign > 0.0d;
                if (facing && distance < bestDistance && !this.host.isSolid(probe)) {
                    best = new Vector3d().setComponent(axis, sign * distance);
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    private void walkAt(Vector3d targetVelocity) {
        double acceleration = this.gait.moveAcceleration();
        Vector3d up = UP.rotate(this.preferredOrientation, new Vector3d());
        Vector3d target = new Vector3d(targetVelocity).fma(-targetVelocity.dot(up), up);
        double speed = target.length();
        if (speed > 1.0e-8d) {
            Vector3d forward = this.forwardDirection();
            forward.fma(-forward.dot(up), up);
            double facing = forward.lengthSquared() < 1.0e-8d ? 0.0d : forward.normalize().dot(target) / speed;
            target.mul(Math.max(0.0d, facing));
        }
        target.fma(this.velocity.dot(up), up);
        if (this.uncomfortable()) {
            moveTowards(this.velocity, target.mul(this.gait.uncomfortableSpeedMultiplier()), acceleration);
            Vector3d intent = new Vector3d(targetVelocity).fma(-targetVelocity.dot(up), up);
            this.walking = intent.lengthSquared() > 1.0e-8d;
        } else {
            moveTowards(this.velocity, target, acceleration);
            Vector3d motion = new Vector3d(this.velocity).fma(-this.velocity.dot(up), up);
            this.walking = motion.lengthSquared() > 1.0e-8d;
        }
    }

    private void rotateTowards(Vector3d targetVector) {
        if (targetVector.lengthSquared() < 1.0e-12d) {
            return;
        }
        Vector3d up = UP.rotate(this.preferredOrientation, new Vector3d());
        Vector3d direction = new Vector3d(targetVector).normalize();
        Vector3d planar = new Vector3d(direction).fma(-direction.dot(up), up);
        if (this.uncomfortable() || planar.lengthSquared() < 1.0e-8d) {
            planar.set(FORWARD).rotate(this.preferredOrientation);
        }
        double leeway = this.gait.pitchLeewayRadians();
        double pitch = Math.max(-leeway, Math.min(leeway, Math.asin(Math.max(-1.0d, Math.min(1.0d, direction.dot(up))))));
        Quaterniond targetOrientation = orientationFrom(up, planar).rotateX(-pitch);
        Quaterniond eased = new Quaterniond(this.orientation).slerp(targetOrientation, 1.0d - this.gait.rotationLerp());
        Quaterniond delta = eased.mul(new Quaterniond(this.orientation).invert(), new Quaterniond());
        AxisAngle4d axisAngle = new AxisAngle4d().set(delta);
        Vector3d desired = axisAngle.angle < 1.0e-8d ? new Vector3d() : new Vector3d(axisAngle.x, axisAngle.y, axisAngle.z).mul(axisAngle.angle);
        this.rotatingYaw = desired.lengthSquared() > 1.0e-6d;

        int grounded = 0;
        for (Leg leg : this.legs) {
            if (leg.isGrounded()) {
                grounded++;
            }
        }
        moveTowards(this.rotationalVelocity, desired, this.gait.rotateAcceleration() * grounded / this.legs.length);
    }

    private boolean uncomfortable() {
        for (Leg leg : this.legs) {
            if (leg.isUncomfortable() && !leg.moving) {
                return true;
            }
        }
        return false;
    }

    private void updatePreferredAngles() {
        if (this.legs.length < 2) {
            return;
        }
        Vector3dc frontLeft = this.legs[0].supportPosition();
        Vector3dc frontRight = this.legs[1].supportPosition();
        Vector3dc backLeft = this.legs[this.legs.length - 2].supportPosition();
        Vector3dc backRight = this.legs[this.legs.length - 1].supportPosition();
        Vector3d forward = new Vector3d(frontLeft).sub(backLeft).add(frontRight).sub(backRight).mul(0.5d);

        Vector3d sideways = new Vector3d();
        for (int i = 0; i + 1 < this.legs.length; i += 2) {
            sideways.add(this.legs[i + 1].supportPosition()).sub(this.legs[i].supportPosition());
        }

        Vector3d up = UP.rotate(this.preferredOrientation, new Vector3d());
        Vector3d fitted = sideways.cross(forward);
        Vector3d centroid = new Vector3d();
        for (Leg leg : this.legs) {
            centroid.add(leg.supportPosition());
        }
        double side = new Vector3d(this.position).sub(centroid.div(this.legs.length)).dot(fitted);
        if (side < 0.0d || side == 0.0d && fitted.dot(up) < 0.0d) {
            fitted.negate();
        }
        if (fitted.lengthSquared() > 1.0e-8d) {
            up.lerp(fitted.normalize(), 1.0d - this.gait.preferredRotationLerp()).normalize();
        }
        if (!this.gait.grip()) {
            Vector3d tilt = new Vector3d(up.x, 0.0d, up.z);
            double maxTilt = Math.sin(MAX_UPRIGHT_TILT);
            if (up.y < Math.cos(MAX_UPRIGHT_TILT) || tilt.length() > maxTilt) {
                tilt.normalize(maxTilt);
                up.set(tilt.x, Math.cos(MAX_UPRIGHT_TILT), tilt.z);
            }
        } else if (!this.hasGroundTarget()) {
            new Quaterniond().slerp(new Quaterniond().rotationTo(up, UP), AIRBORNE_RIGHTING).transform(up).normalize();
        }
        Vector3d bodyForward = this.forwardDirection();
        Vector3d headingForward = new Vector3d(bodyForward).fma(-bodyForward.dot(up), up);
        if (headingForward.lengthSquared() < 1.0e-8d) {
            headingForward.set(FORWARD).rotate(this.preferredOrientation).fma(-headingForward.dot(up), up);
        }
        this.preferredOrientation.set(orientationFrom(up, headingForward));
    }

    private boolean hasGroundTarget() {
        for (Leg leg : this.legs) {
            if (leg.groundTarget != null) {
                return true;
            }
        }
        return false;
    }

    private Vector3d preferredPosition() {
        Vector3d up = UP.rotate(this.preferredOrientation, new Vector3d());
        double bodyHeight = this.bodyHeight();

        Vector3d feetSupport = null;
        int count = 0;
        for (Leg leg : this.legs) {
            if (leg.target.grounded) {
                feetSupport = feetSupport == null ? new Vector3d(leg.target.position) : feetSupport.add(leg.target.position);
                count++;
            }
        }
        if (feetSupport != null) {
            feetSupport.div(count);
        }

        Vector3d lookAhead = new Vector3d(this.position).add(this.velocity);
        Hit scan = this.raycast(lookAhead, new Vector3d(up).negate(), bodyHeight + this.gait.maxBodyDistanceFromGround());
        Vector3d scanSupport = scan == null ? null : scan.position();

        Vector3d support = feetSupport;
        if (scanSupport != null && (support == null || scanSupport.dot(up) > support.dot(up))) {
            support = scanSupport;
        }
        if (support == null) {
            return new Vector3d(this.position);
        }
        double heightOffset = new Vector3d(support).sub(this.position).dot(up);
        Vector3d target = new Vector3d(this.position).fma(heightOffset + bodyHeight, up);
        return new Vector3d(this.position).lerp(target, this.gait.bodyHeightCorrectionFactor());
    }

    private @Nullable Contact contact() {
        Vector3d up = UP.rotate(this.scanOrientation(), new Vector3d()).normalize();
        Vector3d centreOfMass = new Vector3d();
        for (Leg leg : this.legs) {
            centreOfMass.add(leg.endEffector);
        }
        centreOfMass.div(this.legs.length).lerp(this.position, 0.5d).fma(0.01d, up);

        List<Vector3d> polygon = new ArrayList<>(this.legs.length);
        for (int i = 0; i < this.legs.length; i += 2) {
            addGrounded(polygon, this.legs[i]);
        }
        for (int i = this.legs.length % 2 == 0 ? this.legs.length - 1 : this.legs.length - 2; i >= 1; i -= 2) {
            addGrounded(polygon, this.legs[i]);
        }
        if (polygon.isEmpty()) {
            return null;
        }
        if (polygon.size() == 1) {
            Vector3d pressure = new Vector3d(polygon.get(0));
            return new Contact(new Vector3d(centreOfMass).sub(pressure).normalize(), pressure, centreOfMass, false);
        }

        Vector3d bodyForward = this.forwardDirection();
        Vector3d forward = new Vector3d(bodyForward).fma(-bodyForward.dot(up), up);
        if (forward.lengthSquared() < 1.0e-8d) {
            forward.set(Math.abs(up.y) < 0.9d ? UP : FORWARD).fma(-forward.dot(up), up);
        }
        forward.normalize();
        Vector3d right = new Vector3d(up).cross(forward);

        double alongUp = 0.0d;
        List<Vector2d> projected = new ArrayList<>(polygon.size());
        for (Vector3d point : polygon) {
            alongUp += point.dot(up);
            projected.add(new Vector2d(point.dot(right), point.dot(forward)));
        }
        alongUp /= polygon.size();
        Vector2d centre = new Vector2d(centreOfMass.dot(right), centreOfMass.dot(forward));
        if (pointInPolygon(centre, projected)) {
            return new Contact(new Vector3d(up), unproject(centre, right, forward, up, alongUp), centreOfMass, true);
        }
        Vector3d pressure = unproject(nearestPointInPolygon(centre, projected), right, forward, up, alongUp);
        return new Contact(new Vector3d(centreOfMass).sub(pressure).normalize(), pressure, centreOfMass, false);
    }

    private static void addGrounded(List<Vector3d> polygon, Leg leg) {
        if (leg.isGrounded()) {
            polygon.add(new Vector3d(leg.endEffector));
        }
    }

    private static Vector3d unproject(Vector2d point, Vector3d right, Vector3d forward, Vector3d up, double alongUp) {
        return new Vector3d(right).mul(point.x).fma(point.y, forward).fma(alongUp, up);
    }

    private boolean canMove(Leg leg) {
        return this.gait.type() == GeoGait.Type.GALLOP ? this.canGallop(leg) : this.canWalk(leg);
    }

    private boolean canWalk(Leg leg) {
        if (!leg.target.grounded) {
            return true;
        }
        boolean atTarget = leg.endEffector.distanceSquared(leg.target.position) < 0.01d;
        boolean supported = this.onGround || this.anyGrounded();
        if (leg.urgent()) {
            return !atTarget && supported && (!this.neighbourStepping(leg.index) || this.groundedExcept(leg) * 2 >= this.legs.length);
        }
        int index = leg.index;
        for (int neighbour : new int[]{index - 2, index + 2, horizontal(index)}) {
            Leg other = this.leg(neighbour);
            if (other != null && (other.moving && other.target.grounded || other.target.grounded && other.timeSinceStopMove < this.gait.crossPairCooldown() || other.urgent() || other.waitingLonger(leg))) {
                return false;
            }
        }
        for (int neighbour : new int[]{diagonalFront(index), diagonalBack(index)}) {
            Leg other = this.leg(neighbour);
            if (other != null && other.target.grounded && other.timeSinceBeginMove < this.gait.samePairCooldown()) {
                return false;
            }
        }
        boolean wantsToMove = leg.isOutsideTriggerZone() || !leg.touchingGround;
        return wantsToMove && !atTarget && supported;
    }

    private boolean canGallop(Leg leg) {
        if (!this.walking) {
            return this.canWalk(leg);
        }
        if (!leg.target.grounded) {
            return true;
        }
        if (!this.onGround && !this.anyGrounded()) {
            return false;
        }
        Leg pair = this.leg(horizontal(leg.index));
        boolean primary = isDiagonal1(leg.index) || pair == null || !pair.target.grounded;
        if (primary) {
            if (this.leg(diagonalFront(leg.index)) != null && leg.timeSinceBeginMove < this.gait.crossPairCooldown()) {
                return false;
            }
            return leg.isOutsideTriggerZone() || !leg.touchingGround;
        }
        boolean cooldown = pair.target.grounded && pair.timeSinceBeginMove < this.gait.samePairCooldown();
        return pair.moving && !cooldown;
    }

    private int groundedExcept(Leg except) {
        int grounded = 0;
        for (Leg leg : this.legs) {
            if (leg != except && leg.isGrounded()) {
                grounded++;
            }
        }
        return grounded;
    }

    private boolean neighbourStepping(int index) {
        for (int neighbour : new int[]{index - 2, index + 2, horizontal(index)}) {
            Leg other = this.leg(neighbour);
            if (other != null && other.moving && other.target.grounded) {
                return true;
            }
        }
        return false;
    }

    private @Nullable Leg leg(int index) {
        return index >= 0 && index < this.legs.length ? this.legs[index] : null;
    }

    private static int[] walkOrder(int legs) {
        int[] order = new int[legs];
        int next = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < legs; i++) {
                if (isDiagonal1(i) == (pass == 0)) {
                    order[next++] = i;
                }
            }
        }
        return order;
    }

    private static boolean isDiagonal1(int leg) {
        boolean left = leg % 2 == 0;
        return (leg / 2) % 2 == 0 ? left : !left;
    }

    private static int horizontal(int leg) {
        return leg % 2 == 0 ? leg + 1 : leg - 1;
    }

    private static int diagonalFront(int leg) {
        return leg % 2 == 0 ? leg - 1 : leg - 3;
    }

    private static int diagonalBack(int leg) {
        return leg % 2 == 0 ? leg + 3 : leg + 1;
    }

    private @Nullable Hit raycast(Vector3dc from, Vector3dc direction, double distance) {
        double length = direction.length();
        if (length < 1.0e-12d || distance <= 0.0d) {
            return null;
        }
        return this.host.clip(from, new Vector3d(direction).mul(distance / length).add(from));
    }

    private @Nullable Collision resolveCollision(Vector3dc position, Vector3dc direction) {
        double length = direction.length();
        if (length * length < 1.0e-12d) {
            return null;
        }
        Hit hit = this.raycast(new Vector3d(position).sub(direction), direction, length);
        return hit == null || hit.inside() ? null : new Collision(hit.position(), hit.normal());
    }

    private @Nullable Collision sweep(Vector3dc from, Vector3dc to) {
        Vector3d direction = new Vector3d(to).sub(from);
        double length = direction.length();
        if (length < 1.0e-6d) {
            return null;
        }
        Hit hit = this.raycast(from, direction.div(length), length);
        return hit == null || hit.inside() ? null : new Collision(hit.position(), hit.normal());
    }

    private boolean isPassable(Vector3dc point) {
        return !this.host.isSolid(point);
    }

    private static Quaterniond horizontal(Quaterniondc orientation) {
        Vector3d forward = FORWARD.rotate(orientation, new Vector3d());
        forward.y = 0.0d;
        if (forward.lengthSquared() < 1.0e-10d) {
            return new Quaterniond().rotationYXZ(orientation.getEulerAnglesYXZ(new Vector3d()).y, 0.0d, 0.0d);
        }
        return new Quaterniond().rotationTo(FORWARD, forward.normalize());
    }

    private static Quaterniond orientationFrom(Vector3dc up, Vector3dc forward) {
        Vector3d u = new Vector3d(up).normalize();
        Vector3d f = new Vector3d(forward).fma(-forward.dot(u), u);
        if (f.lengthSquared() < 1.0e-8d) {
            f.set(Math.abs(u.y) < 0.9d ? UP : FORWARD).fma(-f.dot(u), u);
        }
        f.normalize();
        Vector3d right = new Vector3d(u).cross(f);
        return new Quaterniond().setFromNormalized(new Matrix3d(right, u, f));
    }

    private static void scaleTangential(Vector3d vector, Vector3dc axis, double factor) {
        Vector3d unit = new Vector3d(axis).normalize();
        double along = vector.dot(unit);
        vector.fma(-along, unit).mul(factor).fma(along, unit);
    }

    private static void moveTowards(Vector3d value, Vector3dc target, double speed) {
        double distance = value.distance(target);
        if (distance <= speed) {
            value.set(target);
        } else {
            value.lerp(target, speed / distance);
        }
    }

    private static double moveTowards(double value, double target, double speed) {
        double distance = target - value;
        return Math.abs(distance) < speed ? target : value + speed * Math.signum(distance);
    }

    private static double lerp(double from, double to, double t) {
        return from * (1.0d - t) + to * t;
    }

    private static boolean pointInPolygon(Vector2d point, List<Vector2d> polygon) {
        int count = 0;
        for (int i = 0; i < polygon.size(); i++) {
            Vector2d a = polygon.get(i);
            Vector2d b = polygon.get((i + 1) % polygon.size());
            if (a.y <= point.y && b.y > point.y || b.y <= point.y && a.y > point.y) {
                double intersect = a.x + (point.y - a.y) * (b.x - a.x) / (b.y - a.y);
                if (intersect < point.x) {
                    count++;
                }
            }
        }
        return count % 2 == 1;
    }

    private static Vector2d nearestPointInPolygon(Vector2d point, List<Vector2d> polygon) {
        Vector2d closest = polygon.get(0);
        double closestDistance = point.distance(closest);
        for (int i = 0; i < polygon.size(); i++) {
            Vector2d a = polygon.get(i);
            Vector2d b = polygon.get((i + 1) % polygon.size());
            double abX = b.x - a.x;
            double abY = b.y - a.y;
            double lengthSquared = abX * abX + abY * abY;
            double t = lengthSquared < 1.0e-12d ? 0.0d : Math.max(0.0d, Math.min(1.0d, ((point.x - a.x) * abX + (point.y - a.y) * abY) / lengthSquared));
            Vector2d onLine = new Vector2d(a.x + t * abX, a.y + t * abY);
            double distance = point.distance(onLine);
            if (distance < closestDistance) {
                closest = onLine;
                closestDistance = distance;
            }
        }
        return closest;
    }

    private static double segmentDistanceSquared(Vector3dc start, Vector3dc end, Vector3dc point) {
        double abX = end.x() - start.x();
        double abY = end.y() - start.y();
        double abZ = end.z() - start.z();
        double lengthSquared = abX * abX + abY * abY + abZ * abZ;
        double t = 0.0d;
        if (lengthSquared >= 1.0e-12d) {
            t = Math.max(0.0d, Math.min(1.0d, ((point.x() - start.x()) * abX + (point.y() - start.y()) * abY + (point.z() - start.z()) * abZ) / lengthSquared));
        }
        double dx = point.x() - (start.x() + abX * t);
        double dy = point.y() - (start.y() + abY * t);
        double dz = point.z() - (start.z() + abZ * t);
        return dx * dx + dy * dy + dz * dz;
    }

    private record Contact(Vector3d supportAxis, Vector3d centreOfPressure, Vector3d centreOfMass, boolean stable) {
    }

    private record Collision(Vector3d position, Vector3d normal) {
    }

    private record Target(Vector3d position, Vector3dc normal, boolean grounded) {
    }

    private final class Leg {
        private final int index;
        private final Vector3dc rest;
        private final Vector3dc hip;
        private final double reach;
        private final double fold;
        private final Vector3d restPosition = new Vector3d();
        private final Vector3d lookAheadPosition = new Vector3d();
        private final Vector3d scanStart = new Vector3d();
        private final Vector3d scanVector = new Vector3d();
        private final Vector3d zoneStart = new Vector3d();
        private final Vector3d zoneEnd = new Vector3d();
        private final Vector3d endEffector = new Vector3d();
        private final Vector3d stepStart = new Vector3d();
        private double triggerRadius;
        private @Nullable Target groundTarget;
        private Target target = new Target(new Vector3d(), NO_NORMAL, false);
        private Vector3dc footNormal = NO_NORMAL;
        private boolean touchingGround = true;
        private boolean moving;
        private int timeSinceBeginMove;
        private int timeSinceStopMove;
        private double stepProgress;

        private Leg(int index, Vector3dc rest, Vector3dc hip, double reach, double fold) {
            this.index = index;
            this.rest = new Vector3d(rest);
            this.hip = new Vector3d(hip);
            this.reach = reach;
            this.fold = fold;
        }

        private void place() {
            this.updateMemo();
            this.groundTarget = this.locateGroundTarget();
            this.target = this.groundTarget != null ? this.groundTarget : this.strandedTarget();
            this.endEffector.set(this.target.position);
            this.footNormal = this.target.normal;
            this.touchingGround = true;
            this.moving = false;
        }

        private boolean waitingLonger(Leg other) {
            boolean waiting = !this.moving && this.target.grounded && this.isOutsideTriggerZone() && this.endEffector.distanceSquared(this.target.position) >= 0.01d;
            return waiting && this.timeSinceStopMove > other.timeSinceStopMove;
        }

        private boolean urgent() {
            return !this.moving && this.target.grounded && (!this.touchingGround || this.isUncomfortable());
        }

        private boolean holdsTarget() {
            if (!this.target.grounded || this.folded(this.target.position) || !this.withinReach(this.target.position, UNCOMFORTABLE_REACH)) {
                return false;
            }
            Vector3d support = new Vector3d(this.target.normal).mul(-PENETRATION_PROBE).add(this.target.position);
            return GeoWalkerSimulation.this.host.isSolid(support);
        }

        private boolean isGrounded() {
            return this.touchingGround && !this.moving;
        }

        private boolean isOutsideTriggerZone() {
            return segmentDistanceSquared(this.zoneStart, this.zoneEnd, this.endEffector) > this.triggerRadius * this.triggerRadius;
        }

        private boolean isUncomfortable() {
            Vector3dc foot = this.endEffector;
            Vector3dc target = this.target.position;
            if (this.folded(foot) && !this.folded(target)) {
                return true;
            }
            if (this.inComfortZone(foot)) {
                return false;
            }
            if (!this.withinReach(foot, UNCOMFORTABLE_REACH) || this.swept(foot) && !this.swept(target)) {
                return true;
            }
            double radius = GeoWalkerSimulation.this.gait.comfortRadius();
            return Math.sqrt(segmentDistanceSquared(this.zoneStart, this.zoneEnd, foot)) > Math.sqrt(segmentDistanceSquared(this.zoneStart, this.zoneEnd, target)) + radius;
        }

        private boolean swept(Vector3dc point) {
            Vector3d up = this.up();
            Vector3d hip = GeoWalkerSimulation.this.hip(this.index, new Vector3d());
            Vector3d rest = new Vector3d(this.restPosition).sub(hip);
            rest.fma(-rest.dot(up), up);
            Vector3d offset = new Vector3d(point).sub(hip);
            offset.fma(-offset.dot(up), up);
            return offset.length() > SWEEP_MIN_REACH * this.reach && rest.dot(offset) < 0.0d;
        }

        private boolean acceptable(Vector3dc point) {
            return !this.folded(point) && !this.swept(point) && (this.inComfortZone(point) || this.withinReach(point, TARGET_REACH));
        }

        private boolean folded(Vector3dc point) {
            return GeoWalkerSimulation.this.hip(this.index, new Vector3d()).distance(point) < this.fold + FOLD_MARGIN;
        }

        private boolean withinReach(Vector3dc point, double fraction) {
            return GeoWalkerSimulation.this.hip(this.index, new Vector3d()).distance(point) <= this.reach * fraction;
        }

        private boolean inComfortZone(Vector3dc point) {
            double radius = GeoWalkerSimulation.this.gait.comfortRadius();
            return segmentDistanceSquared(this.zoneStart, this.zoneEnd, point) <= radius * radius;
        }

        private Vector3dc supportPosition() {
            return this.groundTarget != null ? this.groundTarget.position : this.restPosition;
        }

        private Vector3d up() {
            return UP.rotate(GeoWalkerSimulation.this.scanOrientation(), new Vector3d());
        }

        private void updateMemo() {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            double bodyHeight = walker.bodyHeight();
            this.triggerRadius = walker.triggerRadius();
            Vector3d up = this.up();
            this.restPosition.set(this.rest).add(0.0d, -bodyHeight, 0.0d).rotate(walker.scanOrientation()).add(walker.position);
            this.lookAheadPosition.set(this.restPosition);
            if (walker.walking) {
                Vector3d direction = walker.velocity.lengthSquared() < 1.0e-12d ? walker.forwardDirection() : new Vector3d(walker.velocity).normalize();
                this.lookAheadPosition.fma(this.triggerRadius * walker.gait.lookAheadFraction(), direction);
                rotateAround(this.lookAheadPosition, walker.rotationalVelocity, walker.position);
            }
            this.scanStart.set(this.lookAheadPosition).fma(bodyHeight * SCAN_START, up);
            this.scanVector.set(up).mul(-bodyHeight * SCAN_LENGTH);
            this.zoneStart.set(this.restPosition).fma(bodyHeight * SCAN_START, up);
            this.zoneEnd.set(this.zoneStart).add(this.scanVector);
        }

        private void update() {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            this.timeSinceBeginMove++;
            this.timeSinceStopMove++;

            Vector3d oldTarget = new Vector3d(this.target.position);
            this.groundTarget = this.locateGroundTarget();
            boolean held = this.moving && this.holdsTarget();
            if (this.groundTarget != null && !held) {
                this.target = this.groundTarget;
            }
            if (!held && (!this.target.grounded || !this.acceptable(this.target.position))) {
                this.target = this.strandedTarget();
            }
            if (oldTarget.distanceSquared(this.target.position) > RETARGET_DISTANCE * RETARGET_DISTANCE) {
                this.stepStart.set(this.endEffector);
                this.stepProgress = 0.0d;
            }

            Vector3d previous = new Vector3d(this.endEffector);
            if (!this.isGrounded()) {
                applyBodyMotion(this.endEffector);
                if (this.moving) {
                    applyBodyMotion(this.stepStart);
                }
            }

            boolean stepped = false;
            if (this.moving) {
                stepped = this.updateMove();
            } else if (walker.canMove(this)) {
                this.moving = true;
                this.timeSinceBeginMove = 0;
                this.stepStart.set(this.endEffector);
                this.stepProgress = 0.0d;
                this.touchingGround = false;
            }

            Vector3d down = new Vector3d(0.0d, -1.0d, 0.0d).rotate(walker.scanOrientation());
            Collision collision = null;
            if (!this.isGrounded()) {
                collision = walker.sweep(previous, this.endEffector);
            } else if (walker.host.isSolid(new Vector3d(this.footNormal).mul(PENETRATION_PROBE).add(this.endEffector))) {
                collision = walker.resolveCollision(this.endEffector, down);
            }
            if (collision != null && collision.position.distance(this.target.position) <= this.endEffector.distance(this.target.position)) {
                stepped = true;
                this.touchingGround = true;
                this.endEffector.set(collision.position);
                this.footNormal = collision.normal;
            }
            if (stepped) {
                walker.host.footStep(this.endEffector, down);
            }
        }

        private void applyBodyMotion(Vector3d point) {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            point.add(walker.velocity);
            rotateAround(point, walker.rotationalVelocity, walker.position);
        }

        private boolean updateMove() {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            Vector3d up = this.up();
            Vector3d step = new Vector3d(this.target.position).sub(this.stepStart);
            double distance = Math.max(1.0e-4d, step.fma(-step.dot(up), up).length());
            this.stepProgress = moveTowards(this.stepProgress, 1.0d, walker.gait.legMoveSpeed() / distance);
            double t = this.stepProgress;
            this.endEffector.set(this.stepStart).lerp(this.target.position, t).fma(walker.gait.legLiftHeight() * 4.0d * t * (1.0d - t), up);
            if (this.stepProgress < 1.0d) {
                return false;
            }
            this.moving = false;
            this.timeSinceStopMove = 0;
            this.endEffector.set(this.target.position);
            this.footNormal = this.target.normal;
            Vector3d into = this.footNormal.lengthSquared() > 0.0d ? new Vector3d(this.footNormal).negate() : new Vector3d(up).negate();
            this.touchingGround = walker.raycast(new Vector3d(this.endEffector).fma(-0.001d, into), into, 0.002d) != null;
            return this.touchingGround;
        }

        private @Nullable Target locateGroundTarget() {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            Vector3d up = this.up();
            double scanLength = this.scanVector.length();
            Target main = this.scan(this.scanStart, scanLength);
            if (!walker.gait.scanAlternativeGround()) {
                return main;
            }
            if (main != null) {
                double height = new Vector3d(main.position).sub(this.lookAheadPosition).dot(up);
                if (height >= PREFERRED_MIN_HEIGHT && height <= PREFERRED_MAX_HEIGHT) {
                    return main;
                }
            }

            int axis = Math.abs(up.x) >= Math.abs(up.y) && Math.abs(up.x) >= Math.abs(up.z) ? 0 : Math.abs(up.y) >= Math.abs(up.z) ? 1 : 2;
            int first = axis == 0 ? 1 : 0;
            int second = axis == 2 ? 1 : 2;
            double[] firstValues = alternatives(this.scanStart.get(first));
            double[] secondValues = alternatives(this.scanStart.get(second));

            Vector3d preferred = new Vector3d(this.lookAheadPosition);
            if (!walker.isPassable(new Vector3d(this.lookAheadPosition).add(walker.forwardDirection()))) {
                preferred.fma(walker.gait.scanHeightBias(), up);
            }
            Target best = null;
            double bestDistance = Double.MAX_VALUE;
            Vector3d start = new Vector3d();
            for (double a : firstValues) {
                for (double b : secondValues) {
                    Target candidate;
                    if (a == firstValues[1] && b == secondValues[1]) {
                        candidate = main;
                    } else {
                        start.set(this.scanStart).setComponent(first, a).setComponent(second, b);
                        candidate = this.scan(start, scanLength);
                    }
                    if (candidate != null) {
                        double distance = candidate.position.distanceSquared(preferred);
                        if (distance < bestDistance) {
                            best = candidate;
                            bestDistance = distance;
                        }
                    }
                }
            }
            if (best != null && this.acceptable(best.position)) {
                return best;
            }
            return this.reachAround();
        }

        private @Nullable Target reachAround() {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            Vector3d hip = walker.hip(this.index, new Vector3d());
            if (walker.host.isSolid(hip)) {
                return null;
            }
            double length = this.reach * TARGET_REACH;
            Target best = null;
            double bestDistance = Double.MAX_VALUE;
            for (Vector3dc direction : REACH_DIRECTIONS) {
                Hit hit = walker.raycast(hip, direction, length);
                if (hit != null && !hit.inside()) {
                    double distance = hit.position().distanceSquared(this.lookAheadPosition);
                    if (distance < bestDistance) {
                        best = new Target(hit.position(), hit.normal(), true);
                        bestDistance = distance;
                    }
                }
            }
            return best;
        }

        private @Nullable Target scan(Vector3dc start, double length) {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            Hit hit = walker.raycast(start, this.scanVector, length);
            if (hit == null) {
                Vector3d end = new Vector3d(start).add(this.scanVector);
                Vector3d underBody = new Vector3d(walker.position).fma(-2.0d * walker.bodyHeight(), this.up());
                hit = walker.raycast(end, new Vector3d(underBody).sub(end), end.distance(underBody));
            } else if (hit.inside()) {
                hit = walker.raycast(walker.position, new Vector3d(start).sub(walker.position), walker.position.distance(start));
            }
            return hit == null || hit.inside() ? null : new Target(hit.position(), hit.normal(), true);
        }

        private Target strandedTarget() {
            GeoWalkerSimulation walker = GeoWalkerSimulation.this;
            Vector3d position = new Vector3d(this.lookAheadPosition);
            if (!walker.host.isSolid(position)) {
                return new Target(position, NO_NORMAL, false);
            }
            Vector3d hip = walker.hip(this.index, new Vector3d());
            Collision collision = walker.sweep(hip, position);
            if (collision != null && !this.folded(collision.position)) {
                return new Target(collision.position, collision.normal, false);
            }
            Vector3d exit = walker.exit(position, hip);
            return exit == null ? new Target(position, NO_NORMAL, false) : new Target(position.add(exit), new Vector3d(exit).normalize(), false);
        }
    }

    private static Vector3dc[] sphere(int count) {
        Vector3dc[] directions = new Vector3dc[count];
        double golden = Math.PI * (3.0d - Math.sqrt(5.0d));
        for (int i = 0; i < count; i++) {
            double y = 1.0d - 2.0d * (i + 0.5d) / count;
            double radius = Math.sqrt(1.0d - y * y);
            directions[i] = new Vector3d(Math.cos(golden * i) * radius, y, Math.sin(golden * i) * radius);
        }
        return directions;
    }

    private static double[] alternatives(double value) {
        return new double[]{Math.floor(value) - ALTERNATIVE_MARGIN, value, Math.ceil(value) + ALTERNATIVE_MARGIN};
    }

    private static void rotateAround(Vector3d point, Vector3dc angularVelocity, Vector3dc origin) {
        double angle = angularVelocity.length();
        if (angle < 1.0e-12d) {
            return;
        }
        point.sub(origin).rotateAxis(angle, angularVelocity.x() / angle, angularVelocity.y() / angle, angularVelocity.z() / angle).add(origin);
    }
}
