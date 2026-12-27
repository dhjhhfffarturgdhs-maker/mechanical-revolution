package dev.mechanicalrevolution.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModEntities;

/**
 * Blocks moved by a bearing, an actuator or a winch. Drills, saws and harvesters keep working on the way and fill the chests
 * and crates that travel along.
 */
public class ContraptionEntity extends FrameEntity {
	/** After this time without its mover a structure settles on the nearest place of the grid. */
	private static final int PATIENCE = 60;
	private static final Vector3 CENTRE = new Vector3(0.5, 0.5, 0.5);

	private Direction.Axis axis = Direction.Axis.Y;
	private double angle;
	private int ticksAlone;

	public ContraptionEntity(EntityType<? extends ContraptionEntity> type, Level level) {
		super(type, level);
	}

	/** Takes a structure out of the world and turns it into an entity. */
	public static ContraptionEntity create(ServerLevel level, MovingStructure structure, BlockPos origin, Direction.Axis axis) {
		ContraptionEntity entity = new ContraptionEntity(ModEntities.CONTRAPTION, level);
		StructureAssembler.lift(level, structure, origin);
		entity.setStructure(structure);
		entity.axis = axis;
		entity.place(frameAt(origin, Rotation.IDENTITY));
		level.addFreshEntity(entity);
		entity.takeOverSeats(level, origin);
		return entity;
	}

	/** Frame of a structure whose first block sits at a place of the grid. */
	public static MovingFrame frameAt(BlockPos origin, Rotation rotation) {
		return new MovingFrame(CENTRE, new Vector3(origin.getX(), origin.getY(), origin.getZ()).plus(CENTRE), rotation);
	}

	/** Players hear from the mover a moment later. Until then the structure stands where it has appeared. */
	@Override
	protected void structureChanged() {
		super.structureChanged();

		if (level().isClientSide() && !isPlaced()) {
			place(new MovingFrame(CENTRE, new Vector3(getX(), getY(), getZ()), Rotation.IDENTITY));
		}
	}

	/** Moves the structure. The mover calls this every tick on both sides. */
	public void advance(MovingFrame next, double turned) {
		ticksAlone = 0;
		angle = turned;
		advance(next);
	}

	/** Turns the structure back into blocks. */
	public void settle(BlockPos origin, int quarters) {
		if (level() instanceof ServerLevel server) {
			StructureAssembler.put(server, withCurrentData(), origin, axis, quarters);
			seatEveryone(server, origin, axis, quarters);
			setDown();
			discard();
		}
	}

	@Override
	public void tick() {
		super.tick();

		if (!level().isClientSide() && ++ticksAlone > PATIENCE) {
			Vector3 position = frame().position();
			settle(BlockPos.containing(position.x(), position.y(), position.z()), (int) Math.round(angle / (Math.PI / 2)));
		}
	}

	/**
	 * Lets drills, saws and harvesters on board work.
	 *
	 * @return whether the structure has to wait, because something in front of a tool is still in the way
	 */
	public boolean work(ServerLevel level) {
		return tools.work(level);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		withCurrentData().save(output);
		output.putString("Axis", axis.getSerializedName());
		output.putDouble("Angle", angle);
		Vector3 position = frame().position();
		output.putDouble("FrameX", position.x());
		output.putDouble("FrameY", position.y());
		output.putDouble("FrameZ", position.z());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		setStructure(MovingStructure.load(input));
		String saved = input.getStringOr("Axis", "y");

		for (Direction.Axis candidate : Direction.Axis.values()) {
			axis = candidate.getSerializedName().equals(saved) ? candidate : axis;
		}

		angle = input.getDoubleOr("Angle", 0);
		Vector3 position = new Vector3(input.getDoubleOr("FrameX", getX()), input.getDoubleOr("FrameY", getY()), input.getDoubleOr("FrameZ", getZ()));
		place(new MovingFrame(CENTRE, position, turned(axis, angle)));
	}

	/** Rotation around a positive axis. */
	public static Rotation turned(Direction.Axis axis, double angle) {
		return Rotation.around(new Vector3(axis == Direction.Axis.X ? 1 : 0, axis == Direction.Axis.Y ? 1 : 0, axis == Direction.Axis.Z ? 1 : 0), angle);
	}
}
