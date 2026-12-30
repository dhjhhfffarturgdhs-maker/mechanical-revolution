package dev.dynamicnature.test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/** Types commands like a player and reads what comes back, in the language of the player. */
@SuppressWarnings("UnstableApiUsage")
final class Chat {
    private static final List<String> LINES = new CopyOnWriteArrayList<>();

    private Chat() {}

    static void listen() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> LINES.add(message.getString()));
    }

    static String command(ClientGameTestContext context, String command) {
        LINES.clear();
        context.runOnClient(minecraft -> minecraft.player.connection.sendCommand(command));
        context.waitTicks(30);
        return String.join("\n", LINES);
    }
}
