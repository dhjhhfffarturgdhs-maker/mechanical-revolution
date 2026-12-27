package dev.mechanicalrevolution.blockentity.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

/** Liquid inside a drum that is carried as an item, in droplets. */
public record StoredFluid(FluidVariant variant, long amount) {
	public static final Codec<StoredFluid> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			FluidVariant.CODEC.fieldOf("fluid").forGetter(StoredFluid::variant),
			Codec.LONG.fieldOf("amount").forGetter(StoredFluid::amount)).apply(instance, StoredFluid::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, StoredFluid> STREAM_CODEC = StreamCodec.of((buffer, stored) -> {
		FluidVariant.PACKET_CODEC.encode(buffer, stored.variant);
		buffer.writeLong(stored.amount);
	}, buffer -> new StoredFluid(FluidVariant.PACKET_CODEC.decode(buffer), buffer.readLong()));
}
