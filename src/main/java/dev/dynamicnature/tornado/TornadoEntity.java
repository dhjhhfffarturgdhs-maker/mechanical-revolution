package dev.dynamicnature.tornado;

import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.util.Maths;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A tornado as a real entity of the world.
 *
 * <p>On the server it follows its {@link TornadoTrack}, pulls things in ({@link TornadoForces}) and breaks blocks
 * ({@link TornadoDestruction}). To the clients it sends only three numbers besides its position: size, strength, and
 * how far the funnel reaches down. Everything you see and hear is made from these by the client.</p>
 */
public final class TornadoEntity extends Entity {
    private static final EntityDataAccessor<Integer> SCALE = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> STRENGTH = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TOUCHDOWN = SynchedEntityData.defineId(TornadoEntity.class, EntityDataSerializers.FLOAT);

    /** Smaller changes of strength are not worth a packet. */
    private static final float SYNC_STEP = 0.02F;
    private static final double MOST_CLIMB_PER_TICK = 0.35;
    private static final double VISIBLE_BLOCKS = 420.0;
    /** After a world was opened, it takes a moment until everything in it moves. */
    private static final int CHECKS_UNTIL_LEFT_BEHIND = 3;

    /** Particles, sound and the pull on the own player. Set by the client, empty on a dedicated server. */
    private static volatile Consumer<TornadoEntity> clientTick = tornado -> {};

    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);
    private final TornadoDestruction destruction = new TornadoDestruction();
    private TornadoTrack track;
    private int ticksAtLastCheck = -1;
    private int checksWithoutLife;

    private float strengthBefore;
    private float strengthNow;
    private float touchdownBefore;
    private float touchdownNow;

    public TornadoEntity(EntityType<? extends TornadoEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static void setClientTick(Consumer<TornadoEntity> action) {
        clientTick = action;
    }

    /** Gives the tornado its path. Call this before adding the entity to the world. */
    void start(TornadoTrack newTrack) {
        track = newTrack;
        entityData.set(SCALE, newTrack.scale().ordinal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SCALE, 0);
        builder.define(STRENGTH, 0.0F);
        builder.define(TOUCHDOWN, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel) {
            tickServer(serverLevel);
        } else {
            tickClient();
        }
    }

    private void tickServer(ServerLevel level) {
        if (track == null) start(randomTrack());

        ServerNature nature = ServerNature.get(level);
        double stormHeading = nature == null ? track.heading() : nature.snapshot().windAt(getX(), getZ()).angle();
        track.tick(1.0 / 20.0, stormHeading);

        if (track.isOver()) {
            discard();
            return;
        }
        BlockPos foot = BlockPos.containing(track.x(), getY(), track.z());
        // Some chunks away from the players the world stands still. Behind that border the tornado would be a picture in the
        // landscape, so it stays in front of it and dies.
        if (!level.isPositionEntityTicking(foot)) {
            track.halt(getX(), getZ());
            foot = blockPosition();
        }
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, foot.getX(), foot.getZ());
        setPos(track.x(), Maths.approach(getY(), ground, MOST_CLIMB_PER_TICK), track.z());
        synchronize(STRENGTH, (float) track.strength());
        synchronize(TOUCHDOWN, (float) track.touchdown());

        if (track.touchdown() > 0.55) {
            TornadoRules rules = NatureSettings.get().tornado();
            TornadoForces.pullAll(level, this, rules);
            destruction.tick(level, this, rules);
        }
    }

    private void synchronize(EntityDataAccessor<Float> key, float value) {
        float sent = entityData.get(key);
        if (Math.abs(sent - value) >= SYNC_STEP || value == 0.0F && sent != 0.0F) entityData.set(key, value);
    }

    /** For tornadoes from {@code /summon} and the like, which were never given a path. */
    private TornadoTrack randomTrack() {
        Random dice = new Random();
        TornadoScale scale = TornadoScale.pick(dice, 0.5);
        return new TornadoTrack(scale, dice.nextLong(), getX(), getZ(), dice.nextDouble() * Maths.TWO_PI, 0.0, scale.lifetimeSeconds(dice));
    }

    private void tickClient() {
        interpolation.interpolate();
        // The values arrive in small steps. They are followed softly, so that the funnel never jerks.
        strengthBefore = strengthNow;
        touchdownBefore = touchdownNow;
        strengthNow += (entityData.get(STRENGTH) - strengthNow) * 0.1F;
        touchdownNow += (entityData.get(TOUCHDOWN) - touchdownNow) * 0.1F;
        clientTick.accept(this);
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return interpolation;
    }

    public TornadoScale scale() {
        return TornadoScale.byOrdinal(entityData.get(SCALE));
    }

    /** Current strength from 0 to 1. On the client it is the smoothed value. */
    public double strength() {
        return level().isClientSide() ? strengthNow : track == null ? 0.0 : track.strength();
    }

    public float strength(float partialTick) {
        return strengthBefore + (strengthNow - strengthBefore) * partialTick;
    }

    public float touchdown(float partialTick) {
        return touchdownBefore + (touchdownNow - touchdownBefore) * partialTick;
    }

    /** The wind that this tornado causes at a position, in metres (blocks) per second. */
    public TornadoField.Flow windAt(double x, double y, double z) {
        TornadoScale scale = scale();
        return TornadoField.at(x - getX(), y - getY(), z - getZ(), scale.coreRadius(), scale.maxWind(), scale.height(), strength());
    }

    /**
     * Called once per step of the simulation, to find tornadoes that have been left behind by all players. They cannot notice it
     * themselves, because nothing in their part of the world moves any more.
     */
    boolean isLeftBehind() {
        checksWithoutLife = tickCount == ticksAtLastCheck ? checksWithoutLife + 1 : 0;
        ticksAtLastCheck = tickCount;
        return checksWithoutLife >= CHECKS_UNTIL_LEFT_BEHIND;
    }

    /** Lets the tornado die within the next seconds. */
    public void dissipate() {
        if (track != null) track.dissipate();
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        double lifetime = input.getDoubleOr("lifetime", 0.0);
        // The command /summon comes here as well, without any data and before the tornado stands at its place.
        if (lifetime <= 0.0) return;
        TornadoScale scale = TornadoScale.byOrdinal(input.getIntOr("scale", 0));
        start(new TornadoTrack(scale, input.getLongOr("seed", 0L), getX(), getZ(), input.getDoubleOr("heading", 0.0),
                input.getDoubleOr("age", 0.0), lifetime));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (track == null) return;
        output.putInt("scale", track.scale().ordinal());
        output.putLong("seed", track.seed());
        output.putDouble("heading", track.heading());
        output.putDouble("age", track.age());
        output.putDouble("lifetime", track.lifetime());
    }

    /** Nobody can hurt the wind. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** The funnel is far larger than the box of the entity, so it has to be drawn from much farther away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < VISIBLE_BLOCKS * VISIBLE_BLOCKS;
    }
}
