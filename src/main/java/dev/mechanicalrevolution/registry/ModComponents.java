package dev.mechanicalrevolution.registry;

import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.fluid.StoredFluid;
import dev.mechanicalrevolution.logistics.ArmPoint;

/** Data that items of the mod carry with them. */
public final class ModComponents {
	/** Places a mechanical arm has been taught before it was placed. */
	public static final DataComponentType<List<ArmPoint>> ARM_POINTS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MechanicalRevolution.id("arm_points"), DataComponentType.<List<ArmPoint>>builder().persistent(ArmPoint.LIST_CODEC)
					.networkSynchronized(ArmPoint.LIST_STREAM_CODEC).build());

	/** Content of a drum. */
	public static final DataComponentType<StoredFluid> STORED_FLUID = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MechanicalRevolution.id("stored_fluid"), DataComponentType.<StoredFluid>builder().persistent(StoredFluid.CODEC)
					.networkSynchronized(StoredFluid.STREAM_CODEC).build());

	/** First corner of a space that is about to be welded. */
	public static final DataComponentType<BlockPos> FIRST_CORNER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MechanicalRevolution.id("first_corner"), DataComponentType.<BlockPos>builder().persistent(BlockPos.CODEC)
					.networkSynchronized(BlockPos.STREAM_CODEC).build());

	/** Radio channel of a remote control. */
	public static final DataComponentType<Integer> CHANNEL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MechanicalRevolution.id("channel"), DataComponentType.<Integer>builder().persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT).build());

	private ModComponents() {
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}
