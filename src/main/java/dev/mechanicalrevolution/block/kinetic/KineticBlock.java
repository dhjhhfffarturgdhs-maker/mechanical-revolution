package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.kinetic.KineticPart;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** Base of all blocks that take part in rotation networks. */
public abstract class KineticBlock extends BaseEntityBlock implements KineticPart {
	/** Limits of machines and engines, which are always made of steel. */
	public static final double STEEL_RPM = 2048;
	public static final double STEEL_TORQUE = 12_000;

	private final Supplier<? extends BlockEntityType<?>> type;

	protected KineticBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties);
		this.type = type;
	}

	/** Properties of a steel machine part. */
	public static MechanicalSpec steel(double inertia, double friction) {
		return new MechanicalSpec(inertia, friction, 0.0, STEEL_RPM, STEEL_TORQUE);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return MapCodec.unit(this);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return type.get().create(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
			BlockEntityType<T> blockEntityType) {
		if (level.isClientSide()) {
			return animated() ? (world, pos, blockState, blockEntity) -> {
				if (blockEntity instanceof ClientTicking ticking) {
					ticking.clientTick();
				}
			} : null;
		}

		return working() ? (world, pos, blockState, blockEntity) -> {
			if (blockEntity instanceof ServerTicking ticking && world instanceof ServerLevel server) {
				ticking.serverTick(server);
			}
		} : null;
	}

	/** Whether the block entity needs a server tick. Plain shafts and gears do not. */
	protected boolean working() {
		return false;
	}

	/** Whether the block entity needs a client tick. */
	protected boolean animated() {
		return false;
	}
}
