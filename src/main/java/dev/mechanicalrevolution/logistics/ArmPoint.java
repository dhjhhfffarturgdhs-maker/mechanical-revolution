package dev.mechanicalrevolution.logistics;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** A place where a mechanical arm takes or puts items. */
public record ArmPoint(BlockPos pos, Direction side, boolean target) {
	public static final Codec<ArmPoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(ArmPoint::pos),
			Direction.CODEC.fieldOf("side").forGetter(ArmPoint::side),
			Codec.BOOL.fieldOf("target").forGetter(ArmPoint::target)).apply(instance, ArmPoint::new));
	public static final Codec<List<ArmPoint>> LIST_CODEC = CODEC.listOf();
	public static final StreamCodec<RegistryFriendlyByteBuf, List<ArmPoint>> LIST_STREAM_CODEC = StreamCodec.of((buffer, points) -> {
		buffer.writeVarInt(points.size());

		for (ArmPoint point : points) {
			buffer.writeBlockPos(point.pos);
			buffer.writeByte(point.side.ordinal());
			buffer.writeBoolean(point.target);
		}
	}, buffer -> {
		List<ArmPoint> points = new java.util.ArrayList<>();

		for (int left = buffer.readVarInt(); left > 0; left--) {
			points.add(new ArmPoint(buffer.readBlockPos(),
					Direction.values()[Math.floorMod(buffer.readByte(), Direction.values().length)], buffer.readBoolean()));
		}

		return List.copyOf(points);
	});

	/** How far an arm reaches in blocks. */
	public static final double REACH = 5.0;

	/** Whether an arm standing at a place can get here. */
	public boolean isInReach(BlockPos arm) {
		return pos.distSqr(arm) <= REACH * REACH;
	}
}
