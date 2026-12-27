package dev.mechanicalrevolution.blockentity;

/** A block entity controlled by redstone. */
public interface RedstoneListener {
	/** Called on the server whenever something next to the block changes. */
	void onRedstone(boolean powered);
}
