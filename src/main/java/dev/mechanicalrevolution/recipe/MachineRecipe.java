package dev.mechanicalrevolution.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.item.UnfinishedItem;
import dev.mechanicalrevolution.machine.MachineKind;

/**
 * Something a machine makes. All machines share this class; which one a recipe belongs to follows from its type.
 *
 * @param kind        the machine
 * @param inputs      items that are used up, in any order
 * @param fluid       liquid that is used up
 * @param results     items that come out, some only with a certain chance
 * @param fluidResult liquid that comes out
 * @param ticks       duration at 64 RPM
 */
public record MachineRecipe(MachineKind kind, List<Input> inputs, Optional<FluidPortion> fluid, List<Result> results,
		Optional<FluidPortion> fluidResult, int ticks) implements Recipe<MachineInput> {
	/**
	 * Some items of one sort.
	 *
	 * @param step how many steps of an assembly line they must have behind them, 0 for ordinary items
	 */
	public record Input(Ingredient item, int count, int step) {
		private static final Codec<Input> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Ingredient.CODEC.fieldOf("item").forGetter(Input::item),
				Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Input::count),
				Codec.intRange(0, 64).optionalFieldOf("step", 0).forGetter(Input::step)).apply(instance, Input::new));

		/** Ordinary items. */
		public Input(Ingredient item, int count) {
			this(item, count, 0);
		}

		/** Whether an item is of this sort. Does not look at the number. */
		public boolean fits(ItemStack stack) {
			return item.test(stack) && UnfinishedItem.step(stack) == step;
		}
	}

	/** Some items that come out, always or by luck. */
	public record Result(ItemStack item, float chance) {
		private static final Codec<Result> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ItemStack.STRICT_CODEC.fieldOf("item").forGetter(Result::item),
				Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Result::chance))
				.apply(instance, Result::new));
	}

	/** Checks what the codecs cannot: whether the machine has enough slots and tanks. */
	public MachineRecipe {
		if (inputs.size() > kind.inputs() || results.size() > kind.outputs() || fluid.isPresent() && !kind.takesFluid()
				|| fluidResult.isPresent() && !kind.givesFluid()) {
			throw new IllegalArgumentException("Recipe does not fit into the machine " + kind.id());
		}
	}

	@Override
	public boolean matches(MachineInput input, Level level) {
		return select(input) != null;
	}

	/** Says how many items to take from which slot, or returns null when something is missing. */
	public int @Nullable [] select(MachineInput input) {
		if (fluid.isPresent() && (input.droplets() < fluid.get().droplets() || !fluid.get().fluid().isSame(input.fluid()))) {
			return null;
		}

		int[] taken = new int[input.size()];

		for (Input wanted : inputs) {
			int missing = wanted.count();

			for (int slot = 0; slot < taken.length && missing > 0; slot++) {
				ItemStack stack = input.getItem(slot);
				int available = stack.getCount() - taken[slot];

				if (available > 0 && wanted.fits(stack)) {
					int used = Math.min(available, missing);
					taken[slot] += used;
					missing -= used;
				}
			}

			if (missing > 0) {
				return null;
			}
		}

		return taken;
	}

	/** Whether an item is part of this recipe. */
	public boolean uses(ItemStack stack) {
		return inputs.stream().anyMatch(input -> input.fits(stack));
	}

	@Override
	public ItemStack assemble(MachineInput input, HolderLookup.Provider registries) {
		return results.isEmpty() ? ItemStack.EMPTY : results.getFirst().item().copy();
	}

	@Override
	public RecipeSerializer<? extends Recipe<MachineInput>> getSerializer() {
		return ModRecipes.serializer(kind);
	}

	@Override
	public RecipeType<? extends Recipe<MachineInput>> getType() {
		return ModRecipes.type(kind);
	}

	@Override
	public PlacementInfo placementInfo() {
		return PlacementInfo.NOT_PLACEABLE;
	}

	@Override
	public @Nullable RecipeBookCategory recipeBookCategory() {
		return null;
	}

	/** Keeps the recipe book quiet. The encyclopedia lists machine recipes instead. */
	@Override
	public boolean isSpecial() {
		return true;
	}

	/** Reads and writes the recipes of one machine. */
	static final class Serializer implements RecipeSerializer<MachineRecipe> {
		private final MapCodec<MachineRecipe> codec;
		private final StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec;

		Serializer(MachineKind kind) {
			codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
					Input.CODEC.listOf().optionalFieldOf("ingredients", List.of()).forGetter(MachineRecipe::inputs),
					FluidPortion.CODEC.optionalFieldOf("fluid").forGetter(MachineRecipe::fluid),
					Result.CODEC.listOf().optionalFieldOf("results", List.of()).forGetter(MachineRecipe::results),
					FluidPortion.CODEC.optionalFieldOf("fluid_result").forGetter(MachineRecipe::fluidResult),
					Codec.intRange(1, 72_000).fieldOf("ticks").forGetter(MachineRecipe::ticks))
					.apply(instance, (inputs, fluid, results, fluidResult, ticks) ->
							new MachineRecipe(kind, inputs, fluid, results, fluidResult, ticks)));
			streamCodec = StreamCodec.of(Serializer::write, buffer -> read(kind, buffer));
		}

		private static void write(RegistryFriendlyByteBuf buffer, MachineRecipe recipe) {
			buffer.writeVarInt(recipe.inputs.size());

			for (Input input : recipe.inputs) {
				Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, input.item());
				buffer.writeVarInt(input.count());
				buffer.writeVarInt(input.step());
			}

			writePortion(buffer, recipe.fluid);
			buffer.writeVarInt(recipe.results.size());

			for (Result result : recipe.results) {
				ItemStack.STREAM_CODEC.encode(buffer, result.item());
				buffer.writeFloat(result.chance());
			}

			writePortion(buffer, recipe.fluidResult);
			buffer.writeVarInt(recipe.ticks);
		}

		private static MachineRecipe read(MachineKind kind, RegistryFriendlyByteBuf buffer) {
			List<Input> inputs = new ArrayList<>();

			for (int left = buffer.readVarInt(); left > 0; left--) {
				inputs.add(new Input(Ingredient.CONTENTS_STREAM_CODEC.decode(buffer), buffer.readVarInt(), buffer.readVarInt()));
			}

			Optional<FluidPortion> fluid = readPortion(buffer);
			List<Result> results = new ArrayList<>();

			for (int left = buffer.readVarInt(); left > 0; left--) {
				results.add(new Result(ItemStack.STREAM_CODEC.decode(buffer), buffer.readFloat()));
			}

			return new MachineRecipe(kind, inputs, fluid, results, readPortion(buffer), buffer.readVarInt());
		}

		private static void writePortion(RegistryFriendlyByteBuf buffer, Optional<FluidPortion> portion) {
			buffer.writeBoolean(portion.isPresent());
			portion.ifPresent(present -> FluidPortion.STREAM_CODEC.encode(buffer, present));
		}

		private static Optional<FluidPortion> readPortion(RegistryFriendlyByteBuf buffer) {
			return buffer.readBoolean() ? Optional.of(FluidPortion.STREAM_CODEC.decode(buffer)) : Optional.empty();
		}

		@Override
		public MapCodec<MachineRecipe> codec() {
			return codec;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec() {
			return streamCodec;
		}
	}
}
