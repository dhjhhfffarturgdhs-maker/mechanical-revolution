package dev.mechanicalrevolution.client.guide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import dev.mechanicalrevolution.block.aviation.HubBlock;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.SolarBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ArmBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.CrateBlockEntity;
import dev.mechanicalrevolution.blockentity.warehouse.PackerBlockEntity;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.power.Sunlight;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModComponents;

/** A small arrangement of blocks that is not part of any world: a picture in the encyclopedia whose machines really work. */
final class GuideScene {
	private static final String WATER = "~water";
	private static final double BLADE_SPEED = 7;
	private static final double BELT_SPEED = 0.63;
	private static final double SWING_SECONDS = 1.3;
	private static final double ARM_REACH = 5;
	private static final double CAMERA_SWING = 50;
	/** Time in which the sun of the encyclopedia crosses about a third of the sky. */
	private static final double SUN_SECONDS = 4;

	/** One block. Water has no block model of its own and is drawn separately. */
	record Placed(BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, boolean water) {
	}

	private final List<Placed> blocks = new ArrayList<>();
	private final Map<BlockPos, BlockState> states = new HashMap<>();
	private final Map<BlockPos, BlockEntity> entities = new HashMap<>();
	private final float turn;
	private BlockPos min = BlockPos.ZERO;
	private BlockPos max = BlockPos.ZERO;

	private GuideScene(float turn) {
		this.turn = turn;
	}

	/** Reads one scene of the library. Blocks and properties that do not exist are left out. */
	static GuideScene read(JsonObject json) {
		GuideScene scene = new GuideScene(json.get("turn").getAsFloat());

		for (JsonElement element : json.getAsJsonArray("blocks")) {
			JsonArray entry = element.getAsJsonArray();
			BlockPos pos = new BlockPos(entry.get(0).getAsInt(), entry.get(1).getAsInt(), entry.get(2).getAsInt());
			String name = entry.get(3).getAsString();

			if (name.equals(WATER)) {
				scene.add(new Placed(pos, Blocks.WATER.defaultBlockState(), null, true));
				continue;
			}

			BlockState state = BuiltInRegistries.BLOCK.getValue(Identifier.parse(name)).defaultBlockState();

			for (String pair : entry.get(4).getAsString().split(",")) {
				int equals = pair.indexOf('=');

				if (equals > 0) {
					state = with(state, pair.substring(0, equals), pair.substring(equals + 1));
				}
			}

			ItemStack example = entry.size() > 6 ? example(entry.get(6).getAsString()) : ItemStack.EMPTY;
			scene.add(new Placed(pos, state, blockEntity(pos, state, entry.get(5).getAsFloat(), example), false));
		}

		scene.blocks.removeIf(scene::isHidden);
		scene.hangWires();
		return scene;
	}

	/** Joins all insulators with wires, one after the other in the order in which they are listed. */
	private void hangWires() {
		InsulatorBlockEntity last = null;

		for (Placed placed : blocks) {
			if (placed.blockEntity instanceof InsulatorBlockEntity insulator) {
				if (last != null) {
					InsulatorBlockEntity.connect(last, insulator, Integer.MAX_VALUE);
				}

				last = insulator;
			}
		}
	}

	/** Reads the name of an item. A number behind it says how many steps of an assembly line it has behind it. */
	private static ItemStack example(String text) {
		int mark = text.indexOf('#');
		ItemStack result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(mark < 0 ? text : text.substring(0, mark))));

		if (mark > 0) {
			result.set(ModComponents.ASSEMBLY_STEP, Integer.parseInt(text.substring(mark + 1)));
		}

		return result;
	}

	/** A single block, for the picture at the top of its page. */
	static GuideScene of(Block block) {
		GuideScene scene = new GuideScene(0);
		BlockState state = with(with(with(block.defaultBlockState(), "running", "true"), "lit", "true"), "charge", "4");
		scene.add(new Placed(BlockPos.ZERO, state, blockEntity(BlockPos.ZERO, state, 1, ItemStack.EMPTY), false));
		return scene;
	}

	private static BlockState with(BlockState state, String name, String value) {
		Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
		return property == null ? state : with(state, property, value);
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		Optional<T> parsed = property.getValue(value);
		return parsed.map(found -> state.setValue(property, found)).orElse(state);
	}

	/**
	 * @param example what lies on it or in it, may be empty
	 */
	private static @Nullable BlockEntity blockEntity(BlockPos pos, BlockState state, float speed, ItemStack example) {
		if (!(state.getBlock() instanceof EntityBlock block)) {
			return null;
		}

		BlockEntity blockEntity = block.newBlockEntity(pos, state);

		if (blockEntity instanceof KineticBlockEntity kinetic) {
			kinetic.setNetwork(ClientKinetics.DEMONSTRATION, speed);
		}

		if (blockEntity instanceof Demonstrable demonstrable) {
			if (example.isEmpty()) {
				demonstrable.demonstrate();
			} else {
				demonstrable.demonstrate(example);
			}
		}

		return blockEntity;
	}

	private void add(Placed placed) {
		BlockPos pos = placed.pos;
		boolean first = blocks.isEmpty();
		min = first ? pos : new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
		max = first ? pos : new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
		blocks.add(placed);
		states.put(pos, placed.state);

		if (placed.blockEntity != null) {
			entities.put(pos, placed.blockEntity);
		}
	}

	/** Whether a block is surrounded by full ones on all sides, like most of an airship's envelope. */
	private boolean isHidden(Placed placed) {
		for (Direction side : Direction.values()) {
			if (!stateAt(placed.pos.relative(side)).isSolidRender()) {
				return false;
			}
		}

		return true;
	}

	BlockState stateAt(BlockPos pos) {
		return states.getOrDefault(pos, Blocks.AIR.defaultBlockState());
	}

	@Nullable BlockEntity blockEntityAt(BlockPos pos) {
		return entities.get(pos);
	}

	/** Moves everything that is not moved by a shaft: propellers, items on belts and arms. */
	void animate(double seconds) {
		double onBelt = seconds * BELT_SPEED;

		for (Placed placed : blocks) {
			if (placed.blockEntity instanceof AircraftPartBlockEntity part && placed.state.getBlock() instanceof HubBlock) {
				part.setAngle((float) (seconds * BLADE_SPEED % (2 * Math.PI)));
			} else if (placed.blockEntity instanceof ConveyorBlockEntity belt && belt.factor() != 0) {
				// Items on all belts have the same position, so one seems to follow the other from belt to belt.
				belt.line().cargo().forEach(cargo -> cargo.place(onBelt - Math.floor(onBelt)));
			} else if (placed.blockEntity instanceof PackerBlockEntity packer) {
				packer.show(onBelt - Math.floor(onBelt));
			} else if (placed.blockEntity instanceof SolarBlockEntity solar && placed.state.is(ModBlocks.SOLAR_TRACKER)) {
				solar.show(Sunlight.GREATEST_TILT * Math.sin(seconds / SUN_SECONDS));
			} else if (placed.blockEntity instanceof CameraBlockEntity camera) {
				camera.show(CAMERA_SWING * Math.sin(seconds / 2));
			} else if (placed.blockEntity instanceof ArmBlockEntity arm) {
				swing(arm, seconds / SWING_SECONDS);
			}
		}
	}

	/** Lets an arm carry items from the crate next to it to all furnaces in reach, one after the other. */
	private void swing(ArmBlockEntity arm, double time) {
		BlockPos source = null;
		List<BlockPos> targets = new ArrayList<>();

		for (Placed placed : blocks) {
			if (!placed.pos.closerThan(arm.getBlockPos(), ARM_REACH)) {
				continue;
			} else if (placed.blockEntity instanceof CrateBlockEntity) {
				source = placed.pos;
			} else if (placed.state.is(Blocks.FURNACE)) {
				targets.add(placed.pos);
			}
		}

		if (source == null || targets.isEmpty()) {
			return;
		}

		long swing = (long) Math.floor(time);
		// Stops for a moment at both ends.
		double progress = Math.min(1, (time - swing) * 1.3);
		BlockPos target = targets.get((int) (swing / 2 % targets.size()));

		if (swing % 2 == 0) {
			arm.show(source, target, progress, new ItemStack(Items.IRON_INGOT));
		} else {
			arm.show(target, source, progress, ItemStack.EMPTY);
		}
	}

	List<Placed> blocks() {
		return blocks;
	}

	/** Angle in degrees by which the camera is turned at first. */
	float turn() {
		return turn;
	}

	float centreX() {
		return (min.getX() + max.getX() + 1) / 2.0F;
	}

	float centreY() {
		return (min.getY() + max.getY() + 1) / 2.0F;
	}

	float centreZ() {
		return (min.getZ() + max.getZ() + 1) / 2.0F;
	}

	/** Pixels per block at which the scene fits into a frame from every side. */
	float scale(int width, int height) {
		double deep = Math.hypot(max.getX() - min.getX() + 1, max.getZ() - min.getZ() + 1);
		double tall = (max.getY() - min.getY() + 1) * Math.cos(SceneRenderer.TILT) + deep * Math.sin(SceneRenderer.TILT);
		return (float) (0.94 * Math.min(width / deep, height / tall));
	}
}
