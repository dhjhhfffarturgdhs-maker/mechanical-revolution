package dev.mechanicalrevolution.warehouse;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What is in a parcel and where it has to go. Nobody may change the stacks, take copies instead.
 *
 * @param address name of the place, may be empty
 */
public record Parcel(String address, List<ItemStack> content) {
	/** Most stacks that fit in. */
	public static final int SLOTS = 9;
	private static final int LONGEST_ADDRESS = 128;
	private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> CONTENT = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS));

	public static final Codec<Parcel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.optionalFieldOf("address", "").forGetter(Parcel::address),
			ItemStack.CODEC.listOf().optionalFieldOf("content", List.of()).forGetter(Parcel::content)).apply(instance, Parcel::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, Parcel> STREAM_CODEC = StreamCodec.of((buffer, parcel) -> {
		buffer.writeUtf(parcel.address, LONGEST_ADDRESS);
		CONTENT.encode(buffer, parcel.content);
	}, buffer -> new Parcel(buffer.readUtf(LONGEST_ADDRESS), CONTENT.decode(buffer)));

	public Parcel {
		content = content.stream().filter(stack -> !stack.isEmpty()).limit(SLOTS).map(ItemStack::copy).toList();
	}

	/** Stacks have no equality of their own, so two parcels with the same things would seem different. */
	@Override
	public boolean equals(Object other) {
		return this == other || other instanceof Parcel parcel && address.equals(parcel.address) && ItemStack.listMatches(content, parcel.content);
	}

	@Override
	public int hashCode() {
		return 31 * address.hashCode() + ItemStack.hashStackList(content);
	}
}
