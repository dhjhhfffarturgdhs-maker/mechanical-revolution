package dev.mechanicalrevolution.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.registry.ModEntities;

/** An invisible space whose blocks are welded together. Players holding a welder see its outline. */
public class WeldEntity extends Entity {
	/** Longest side of a welded space in blocks. */
	public static final int MAX_SIZE = 32;
	private static final EntityDataAccessor<BlockPos> FROM = SynchedEntityData.defineId(WeldEntity.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<BlockPos> TO = SynchedEntityData.defineId(WeldEntity.class, EntityDataSerializers.BLOCK_POS);
	private static final int OUTLINE = 0xFFFFB53A;

	public WeldEntity(EntityType<? extends WeldEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Welds everything between two corners, both included. */
	public WeldEntity(Level level, BlockPos first, BlockPos second) {
		this(ModEntities.WELD, level);
		entityData.set(FROM, new BlockPos(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()),
				Math.min(first.getZ(), second.getZ())));
		entityData.set(TO, new BlockPos(Math.max(first.getX(), second.getX()), Math.max(first.getY(), second.getY()),
				Math.max(first.getZ(), second.getZ())));
		setPos(space().getCenter());
	}

	public BlockPos from() {
		return entityData.get(FROM);
	}

	public BlockPos to() {
		return entityData.get(TO);
	}

	public boolean contains(BlockPos pos) {
		BlockPos from = from();
		BlockPos to = to();
		return pos.getX() >= from.getX() && pos.getX() <= to.getX() && pos.getY() >= from.getY() && pos.getY() <= to.getY()
				&& pos.getZ() >= from.getZ() && pos.getZ() <= to.getZ();
	}

	public AABB space() {
		BlockPos from = from();
		BlockPos to = to();
		return new AABB(from.getX(), from.getY(), from.getZ(), to.getX() + 1, to.getY() + 1, to.getZ() + 1);
	}

	@Override
	protected AABB makeBoundingBox(Vec3 position) {
		// Called by the constructor of Entity before the corners exist.
		return entityData == null ? new AABB(position, position) : space();
	}

	@Override
	public void tick() {
		if (level().isClientSide() && ClientBridge.isWelding()) {
			Gizmos.cuboid(space().inflate(0.01), GizmoStyle.stroke(OUTLINE, 3.0F));
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(FROM, BlockPos.ZERO);
		builder.define(TO, BlockPos.ZERO);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		setBoundingBox(space());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		input.read("From", BlockPos.CODEC).ifPresent(pos -> entityData.set(FROM, pos));
		input.read("To", BlockPos.CODEC).ifPresent(pos -> entityData.set(TO, pos));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("From", BlockPos.CODEC, from());
		output.store("To", BlockPos.CODEC, to());
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}
}
