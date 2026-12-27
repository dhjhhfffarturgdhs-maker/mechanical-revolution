package dev.mechanicalrevolution.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.material.Fluid;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;

/** An amount of liquid in a recipe, written as thousandths of a bucket. */
public record FluidPortion(Fluid fluid, int millibuckets) {
	public static final Codec<FluidPortion> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BuiltInRegistries.FLUID.byNameCodec().fieldOf("id").forGetter(FluidPortion::fluid),
			Codec.intRange(1, 16_000).fieldOf("millibuckets").forGetter(FluidPortion::millibuckets))
			.apply(instance, FluidPortion::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, FluidPortion> STREAM_CODEC = StreamCodec.of((buffer, portion) -> {
		ByteBufCodecs.registry(Registries.FLUID).encode(buffer, portion.fluid);
		buffer.writeVarInt(portion.millibuckets);
	}, buffer -> new FluidPortion(ByteBufCodecs.registry(Registries.FLUID).decode(buffer), buffer.readVarInt()));

	/** The amount in the unit of the Fabric API. */
	public long droplets() {
		return millibuckets * (FluidConstants.BUCKET / 1000);
	}
}
