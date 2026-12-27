package dev.mechanicalrevolution.blockentity;

/** A block entity that animates something every tick for the players who can see it. */
public interface ClientTicking {
	void clientTick();
}
