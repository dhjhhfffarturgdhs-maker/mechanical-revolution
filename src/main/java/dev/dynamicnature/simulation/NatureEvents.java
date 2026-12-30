package dev.dynamicnature.simulation;

import dev.dynamicnature.commands.NatureCommand;
import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.networking.Network;
import dev.dynamicnature.temperature.TemperatureSystem;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Connects the server side of the mod with the game. Fabric calls these methods when something happens. */
public final class NatureEvents {
    private NatureEvents() {}

    public static void register() {
        ServerWorldEvents.LOAD.register((server, level) -> ServerNature.open(level));
        ServerWorldEvents.UNLOAD.register((server, level) -> ServerNature.close(level));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ServerNature.closeAll());
        ServerTickEvents.END_WORLD_TICK.register(NatureEvents::afterLevelTick);
        ServerTickEvents.END_SERVER_TICK.register(NatureEvents::afterServerTick);

        // The client starts with empty hands in every new dimension, so it gets everything at once.
        ServerPlayerEvents.JOIN.register(NatureEvents::greet);
        ServerPlayerEvents.AFTER_RESPAWN.register((before, player, alive) -> greet(player));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> greet(player));
        ServerPlayerEvents.LEAVE.register(TemperatureSystem::forget);

        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> NatureCommand.register(dispatcher));
    }

    private static void afterLevelTick(ServerLevel level) {
        ServerNature nature = ServerNature.get(level);
        // "/tick freeze" stops everything except the players, so the weather has to stop as well.
        if (nature != null && level.tickRateManager().runsNormally()) nature.tick();
        for (ServerPlayer player : level.players()) TemperatureSystem.tick(player);
    }

    private static void afterServerTick(MinecraftServer server) {
        if (server.getTickCount() % ConfigFiles.CHECK_INTERVAL == 0) ConfigFiles.checkCommon();
    }

    private static void greet(ServerPlayer player) {
        TemperatureSystem.forget(player);
        ServerNature nature = ServerNature.get(player.level());
        if (nature != null) Network.sendNature(player, nature.snapshot());
    }
}
