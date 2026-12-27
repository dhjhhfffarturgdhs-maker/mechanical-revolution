package dev.mechanicalrevolution.blockentity;

/**
 * Blocks that should look busy in the pictures of the encyclopedia. These pictures are not part of any world, so nobody fills
 * their tanks or puts anything on their belts.
 */
public interface Demonstrable {
	/** Puts in an example of whatever this block works with. Only called for blocks outside any world. */
	void demonstrate();
}
