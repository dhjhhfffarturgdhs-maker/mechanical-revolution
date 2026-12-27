package dev.mechanicalrevolution.blockentity;

import net.minecraft.server.level.ServerLevel;

/** A block entity that does something every tick on the server. */
public interface ServerTicking {
	void serverTick(ServerLevel level);
}
