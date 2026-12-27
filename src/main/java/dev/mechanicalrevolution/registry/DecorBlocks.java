package dev.mechanicalrevolution.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.block.aviation.AircraftPartBlock;

/**
 * Building blocks that come in families: painted hulls in all sixteen colours, bricks, tiles and plates with stairs and slabs.
 * They have a page of their own in the creative inventory, in the order below.
 */
public final class DecorBlocks {
	/** A material that exists as block, stairs and slab. */
	private record Material(String name, MapColor colour, SoundType sound) {
	}

	/** Names, colours and sounds of the materials. The tools that draw the textures read this list, too. */
	private static final List<Material> MATERIALS = List.of(
			new Material("industrial_bricks", MapColor.COLOR_RED, SoundType.STONE),
			new Material("sooty_bricks", MapColor.COLOR_BLACK, SoundType.STONE),
			new Material("concrete_panel", MapColor.STONE, SoundType.STONE),
			new Material("concrete_tiles", MapColor.STONE, SoundType.STONE),
			new Material("checker_plate", MapColor.METAL, SoundType.METAL),
			new Material("rusted_steel", MapColor.TERRACOTTA_ORANGE, SoundType.METAL),
			new Material("steel_tiles", MapColor.COLOR_GRAY, SoundType.METAL),
			new Material("copper_tiles", MapColor.COLOR_ORANGE, SoundType.METAL),
			new Material("brass_tiles", MapColor.GOLD, SoundType.METAL),
			new Material("zinc_tiles", MapColor.CLAY, SoundType.METAL));

	private static final List<Block> ALL = new ArrayList<>();
	private static final List<Block> SEE_THROUGH = new ArrayList<>();

	static {
		for (Material material : MATERIALS) {
			family(material.name, Block::new, () -> BlockBehaviour.Properties.of().mapColor(material.colour).strength(2.0F, 6.0F).sound(material.sound));
		}

		seeThrough("industrial_glass", TransparentBlock::new, glass());
		seeThrough("industrial_glass_pane", properties -> new IronBarsBlock(properties) {
		}, glass());
		seeThrough("brass_glass", TransparentBlock::new, glass());
		seeThrough("brass_glass_pane", properties -> new IronBarsBlock(properties) {
		}, glass());
		seeThrough("steel_bars", properties -> new IronBarsBlock(properties) {
		}, metalwork());
		seeThrough("mesh_fence", properties -> new IronBarsBlock(properties) {
		}, metalwork());
		seeThrough("steel_ladder", properties -> new LadderBlock(properties) {
		}, metalwork().strength(1.0F, 3.0F));
		// Opens by hand, unlike iron doors.
		seeThrough("steel_door", properties -> new DoorBlock(BlockSetType.COPPER, properties) {
		}, metalwork());
		seeThrough("steel_trapdoor", properties -> new TrapDoorBlock(BlockSetType.COPPER, properties) {
		}, metalwork());

		for (DyeColor colour : DyeColor.values()) {
			family(colour.getName() + "_airframe", properties -> new AircraftPartBlock(properties, PartKind.AIRFRAME),
					() -> BlockBehaviour.Properties.of().mapColor(colour).strength(1.2F, 4.0F).sound(SoundType.METAL));
		}

		for (DyeColor colour : DyeColor.values()) {
			// These four have been there from the beginning, the first one without a colour in its name.
			if (colour != DyeColor.WHITE && colour != DyeColor.RED && colour != DyeColor.YELLOW && colour != DyeColor.BLUE) {
				add(colour.getName() + "_envelope", properties -> new AircraftPartBlock(properties, PartKind.ENVELOPE),
						BlockBehaviour.Properties.of().mapColor(colour).strength(0.5F, 1.0F).sound(SoundType.WOOL).ignitedByLava());
			}
		}
	}

	private DecorBlocks() {
	}

	private static BlockBehaviour.Properties glass() {
		return BlockBehaviour.Properties.of().strength(0.6F, 3.0F).sound(SoundType.GLASS).noOcclusion();
	}

	private static BlockBehaviour.Properties metalwork() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion();
	}

	private static Block add(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Block block = ModBlocks.registerWithItem(name, factory, properties, BlockItem::new);
		ALL.add(block);
		return block;
	}

	private static void seeThrough(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		SEE_THROUGH.add(add(name, factory, properties));
	}

	private static void family(String name, Function<BlockBehaviour.Properties, Block> factory,
			Supplier<BlockBehaviour.Properties> properties) {
		Block full = add(name, factory, properties.get());
		add(name + "_stairs", own -> new StairBlock(full.defaultBlockState(), own), properties.get());
		add(name + "_slab", SlabBlock::new, properties.get());
	}

	/** All blocks in the order of the creative inventory. */
	public static List<Block> all() {
		return Collections.unmodifiableList(ALL);
	}

	/** Blocks with holes in their textures. */
	public static List<Block> seeThrough() {
		return Collections.unmodifiableList(SEE_THROUGH);
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}
