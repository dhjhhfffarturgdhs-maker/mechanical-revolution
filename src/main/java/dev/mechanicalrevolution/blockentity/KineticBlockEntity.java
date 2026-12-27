package dev.mechanicalrevolution.blockentity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.kinetic.KineticPart;
import dev.mechanicalrevolution.kinetic.KineticWorld;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.mechanics.MechanicalNode;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.network.ClientBridge;

/** Base of everything that turns. Plain parts such as shafts use this class directly. */
public class KineticBlockEntity extends BlockEntity {
	private int network;
	private float factor = 1.0F;
	private double savedOmega;
	private double savedWear;

	public KineticBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	private KineticPart part() {
		return (KineticPart) getBlockState().getBlock();
	}

	public MechanicalSpec mechanicalSpec() {
		return part().mechanicalSpec(getBlockState());
	}

	public void addPorts(PortList ports) {
		part().addPorts(getBlockState(), ports);
	}

	/** What drives this block, or null. */
	public @Nullable TorqueSource torqueSource() {
		return null;
	}

	/** What this block has to work against, or null. */
	public @Nullable MechanicalLoad mechanicalLoad() {
		return null;
	}

	/** Network this block belongs to, known on both sides. */
	public int network() {
		return network;
	}

	/** Own speed divided by the speed of the network, known on both sides. */
	public float factor() {
		return factor;
	}

	public void setNetwork(int network, float factor) {
		this.network = network;
		this.factor = factor;
	}

	/** Signed speed in rad/s. Players know it a few ticks later than the server. */
	public double omega() {
		if (level != null && level.isClientSide()) {
			return ClientBridge.omega(this);
		}

		MechanicalNode node = node();
		return node == null ? 0.0 : node.omega();
	}

	/** Signed speed in revolutions per minute. */
	public double rpm() {
		return RotationUnits.radPerSecondToRpm(omega());
	}

	private @Nullable MechanicalNode node() {
		return level instanceof ServerLevel server ? KineticWorld.get(server).node(worldPosition) : null;
	}

	/** Call after anything that changes connections, drive or load. */
	protected void refreshNetwork() {
		if (level instanceof ServerLevel server) {
			KineticWorld.get(server).refresh(this);
		}
	}

	/** Saves the block and sends it to all players who can see it. */
	protected void sync() {
		setChanged();

		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public void setBlockState(BlockState state) {
		super.setBlockState(state);
		refreshNetwork();
	}

	public double savedOmega() {
		return savedOmega;
	}

	public double savedWear() {
		return savedWear;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		MechanicalNode node = node();
		output.putDouble("Omega", node == null ? savedOmega : node.omega());
		output.putDouble("Wear", node == null ? savedWear : node.wear());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		savedOmega = input.getDoubleOr("Omega", 0.0);
		savedWear = input.getDoubleOr("Wear", 0.0);
		network = input.getIntOr("Network", network);
		factor = input.getFloatOr("Factor", factor);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveWithoutMetadata(registries);
		tag.putInt("Network", network);
		tag.putFloat("Factor", factor);
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
