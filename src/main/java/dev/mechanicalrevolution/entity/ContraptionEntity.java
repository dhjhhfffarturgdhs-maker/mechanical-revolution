package dev.mechanicalrevolution.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.logistics.CrateBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.CropHarvest;
import dev.mechanicalrevolution.blockentity.machine.DrillBlockEntity;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModEntities;

/**
 * Blocks moved by a bearing, an actuator or a winch. Drills and harvesters keep working on the way and fill the chests and
 * crates that travel along.
 */
public class ContraptionEntity extends FrameEntity {
	/** After this time without its mover a structure settles on the nearest place of the grid. */
	private static final int PATIENCE = 60;
	private static final double TICKS_PER_HARDNESS = 10;

	private final Map<BlockPos, BlockEntity> blockEntities = new LinkedHashMap<>();
	private final Map<BlockPos, Double> drilling = new LinkedHashMap<>();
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
		return entity;
	}

	/** Frame of a structure whose first block sits at a place of the grid. */
	public static MovingFrame frameAt(BlockPos origin, Rotation rotation) {
		Vector3 centre = new Vector3(0.5, 0.5, 0.5);
		return new MovingFrame(centre, new Vector3(origin.getX(), origin.getY(), origin.getZ()).plus(centre), rotation);
	}

	/** Moves the structure. The mover calls this every tick on both sides. */
	public void advance(MovingFrame next, double turned) {
		ticksAlone = 0;
		angle = turned;
		advance(next);
	}

	/** Copies of the block entities on board: containers on the server, pictures for the players. */
	public Collection<BlockEntity> blockEntities() {
		return blockEntities.values();
	}

	@Override
	protected void structureChanged() {
		blockEntities.clear();

		for (MovingStructure.Part part : structure().parts()) {
			if (part.state().getBlock() instanceof EntityBlock block) {
				BlockEntity blockEntity = block.newBlockEntity(part.pos(), part.state());

				if (blockEntity != null) {
					blockEntity.setLevel(level());
					load(blockEntity, part.data());
					blockEntities.put(part.pos(), blockEntity);
				}
			}
		}
	}

	private void load(BlockEntity blockEntity, @Nullable CompoundTag data) {
		if (data != null) {
			try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(MechanicalRevolution.LOGGER)) {
				blockEntity.loadWithComponents(TagValueInput.create(problems, level().registryAccess(), data));
			}
		}
	}

	/** The structure with everything that has been put into its containers on the way. */
	private MovingStructure withCurrentData() {
		List<MovingStructure.Part> parts = new ArrayList<>();

		for (MovingStructure.Part part : structure().parts()) {
			BlockEntity blockEntity = blockEntities.get(part.pos());
			CompoundTag data = blockEntity == null ? part.data() : blockEntity.saveWithFullMetadata(level().registryAccess());
			parts.add(new MovingStructure.Part(part.pos(), part.state(), data));
		}

		return new MovingStructure(parts, structure().welds());
	}

	/** Turns the structure back into blocks. */
	public void settle(BlockPos origin, int quarters) {
		if (level() instanceof ServerLevel server) {
			StructureAssembler.put(server, withCurrentData(), origin, axis, quarters);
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
	 * Lets drills and harvesters on board work.
	 *
	 * @return whether the structure has to wait, because something in front of a drill is still in the way
	 */
	public boolean work(ServerLevel level) {
		boolean waiting = false;

		for (MovingStructure.Part part : structure().parts()) {
			BlockState state = part.state();
			boolean drill = state.is(ModBlocks.DRILL);

			if (!drill && !state.is(ModBlocks.HARVESTER)) {
				continue;
			}

			Direction front = state.getValue(FacingKineticBlock.FACING);
			Vector3 cell = frame().toWorld(new Vector3(part.pos().getX() + 0.5 + front.getStepX(), part.pos().getY() + 0.5 + front.getStepY(),
					part.pos().getZ() + 0.5 + front.getStepZ()));
			BlockPos target = BlockPos.containing(cell.x(), cell.y(), cell.z());

			if (drill) {
				waiting |= drill(level, part.pos(), target);
			} else {
				CropHarvest.harvest(level, target, stack -> stow(level, stack, target));
				CropHarvest.harvest(level, target.below(), stack -> stow(level, stack, target));
			}
		}

		return waiting;
	}

	private boolean drill(ServerLevel level, BlockPos part, BlockPos target) {
		BlockState state = level.getBlockState(target);

		if (!DrillBlockEntity.canDrill(level, target, state)) {
			drilling.remove(part);
			return false;
		}

		double done = drilling.merge(part, 1.0, Double::sum);
		double needed = 1 + TICKS_PER_HARDNESS * state.getDestroySpeed(level, target);
		level.destroyBlockProgress(getId() * 31 + part.hashCode(), target, (int) Math.min(9, 10 * done / needed));

		if (done < needed) {
			return true;
		}

		drilling.remove(part);
		level.destroyBlockProgress(getId() * 31 + part.hashCode(), target, -1);

		for (ItemStack drop : Block.getDrops(state, level, target, level.getBlockEntity(target), null, new ItemStack(Items.DIAMOND_PICKAXE))) {
			stow(level, drop, target);
		}

		level.destroyBlock(target, false);
		return false;
	}

	/** Puts an item into a container on board or drops it. */
	private void stow(ServerLevel level, ItemStack stack, BlockPos found) {
		ItemStack rest = stack;

		for (BlockEntity blockEntity : blockEntities.values()) {
			if (rest.isEmpty()) {
				return;
			}

			if (blockEntity instanceof CrateBlockEntity crate) {
				if (crate.content().amount > 0) {
					try (Transaction transaction = Transaction.openOuter()) {
						rest.shrink((int) crate.content().insert(ItemVariant.of(rest), rest.getCount(), transaction));
						transaction.commit();
					}
				}
			} else if (blockEntity instanceof Container container) {
				rest = HopperBlockEntity.addItem(null, container, rest, null);
			}
		}

		if (!rest.isEmpty()) {
			Block.popResource(level, found, rest);
		}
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
		place(new MovingFrame(new Vector3(0.5, 0.5, 0.5), position, turned(axis, angle)));
	}

	/** Rotation around a positive axis. */
	public static Rotation turned(Direction.Axis axis, double angle) {
		return Rotation.around(new Vector3(axis == Direction.Axis.X ? 1 : 0, axis == Direction.Axis.Y ? 1 : 0, axis == Direction.Axis.Z ? 1 : 0), angle);
	}
}
