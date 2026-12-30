package dev.dynamicnature.test;

import dev.dynamicnature.configuration.CommonConfig;
import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.registry.ModItems;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.tornado.TornadoScale;
import dev.dynamicnature.tornado.TornadoSpawner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Two players in one world. This game opens its world to the network, starts a second game for a friend, and tells him what
 * to do.
 */
@SuppressWarnings("UnstableApiUsage")
public class TogetherClientTest implements FabricClientGameTest {
    private static final String KILL_TORNADOES = "kill @e[type=dynamicnature:tornado]";
    /** The storms of a player may be this many blocks away from their real place. */
    private static final double STORM_ERROR = 20.0;
    /** With a slow server the comparison itself is less exact, because the server counts in whole seconds. */
    private static final double STORM_ERROR_OF_SLOW_SERVER = 32.0;

    /** The way to a common world, as the guides describe it. */
    private static final List<String> BUTTONS = List.of("menu.shareToLan", "selectWorld.allowCommands", "lanServer.start",
            "menu.multiplayer", "selectServer.direct", "addServer.enterIp", "selectServer.select");

    /** Milliseconds the server wastes in every tick. */
    private static volatile int slowness;

    private ClientGameTestContext context;
    private TestServerContext server;
    private Friend friend;
    private String host;
    private String address;
    private final List<String> problems = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext game) {
        context = game;
        Stage.small(context);
        Chat.listen();
        if (Friend.isMe()) {
            Friend.play(context);
            return;
        }
        if (!Files.exists(Path.of("/proc/self/cmdline"))) {
            System.out.println("The test with two players is skipped. It can only start a second game on Linux");
            return;
        }
        ServerTickEvents.END_SERVER_TICK.register(running -> beSlow());
        host = context.computeOnClient(minecraft -> minecraft.getUser().getName());
        Stage.language(context, "uk_ua");
        try (TestSingleplayerContext world = context.worldBuilder()
                .adjustSettings(creator -> creator.getGameRules().set(GameRules.ADVANCE_TIME, true, null)).create()) {
            server = world.getServer();
            world.getClientWorld().waitForChunksRender();
            Stage.prepare(context, server, "survival", 6);
            Stage.shaders(context, SceneQuality.OFF);
            server.runCommand("time set 3000");
            server.runCommand("dn season autumn 40");
            server.runCommand("dn weather storm 0.9 60");
            address = openToNetwork();
            try (Friend second = Friend.invite(context)) {
                friend = second;
                arrive();
                scene("everybody reads the own language", this::readTexts);
                scene("without permission", this::obeyRights);
                scene("frost", this::freeze);
                scene("settings of the host", this::shareSettings);
                scene("a slow server", this::bearSlowServer);
                scene("time stands still", this::stopTime);
                scene("tornado", this::meetTornado);
                scene("a tornado where nothing moves", this::summonBehindBorder);
                scene("a tornado that goes away", this::letTornadoGo);
                scene("far away", this::callTornadoFarAway);
                scene("the Nether", this::visitNether);
                scene("leaving and coming back", this::comeBack);
                scene("with permission", this::receiveRights);
                Stage.check(problems.isEmpty(), "playing together does not work: " + problems);
                friend.sendHome();
            }
        }
        for (String language : List.of("uk_ua", "ru_ru", "en_us")) {
            Stage.language(context, language);
            System.out.println("the buttons in " + language + ": " + context.computeOnClient(minecraft -> BUTTONS.stream()
                    .map(key -> Component.translatable(key).getString()).toList()));
        }
    }

    /** One part of the test. If it fails, the others are tried nevertheless, because two games need a long time to start. */
    private void scene(String name, Runnable scene) {
        System.out.println("--- " + name);
        try {
            scene.run();
        } catch (AssertionError problem) {
            System.out.println("PROBLEM, " + name + ": " + problem.getMessage());
            problems.add(name + ": " + problem.getMessage());
        }
        // The next part starts with two living players and without a tornado.
        server.runCommand(KILL_TORNADOES);
        friend.ask("live");
    }

    /** Opens the world like a player: Esc, "Open to LAN", "Start LAN World". */
    private String openToNetwork() {
        // Nobody has an account here. At home Minecraft asks its own servers whether the friend is who he claims to be.
        server.runOnServer(running -> running.setUsesAuthentication(false));
        Stage.large(context);
        context.setScreen(() -> new PauseScreen(true));
        context.waitTicks(3);
        Stage.picture(context, "together-1-pause");
        context.clickScreenButton("menu.shareToLan");
        context.waitTicks(2);
        // The friend shall not be able to cheat at first.
        if (server.computeOnServer(running -> running.getWorldData().isAllowCommands())) context.clickScreenButton("selectWorld.allowCommands");
        context.waitTicks(2);
        Stage.picture(context, "together-2-network");
        context.clickScreenButton("lanServer.start");
        context.waitTicks(20);
        Stage.picture(context, "together-3-open");
        Stage.small(context);
        int port = server.computeOnServer(MinecraftServer::getPort);
        System.out.println("the world is open at port " + port);
        Stage.check(port > 0, "the world was not opened");
        return "localhost:" + port;
    }

    /** Right after joining the friend must know everything, and both must see each other. */
    private void arrive() {
        int waited = Integer.parseInt(friend.ask("join " + address));
        System.out.println("the friend knows the weather " + waited + " ticks after joining");
        Stage.check(waited <= 20, "the friend had to wait " + waited + " ticks for the weather");
        server.runCommand("gamemode survival @a");
        meet();
        agree("after joining");
        Stage.check(Report.of(context).has("otherX"), "the host does not see the friend");
        Stage.check(friend.look().has("otherX"), "the friend does not see the host");
        Stage.large(context);
        Stage.picture(context, "together-4-host");
        Stage.small(context);
        friend.ask("picture together-4-friend");
    }

    /** Puts both in front of each other. */
    private void meet() {
        server.runCommand("tp " + host + " 0.5 -60 0.5 0 0");
        server.runCommand("tp " + Friend.NAME + " 0.5 -60 6.5 180 0");
        context.waitTicks(40);
    }

    /** Season, weather, wind, storms and settings must be the same for the server and for both players. */
    private void agree(String moment) {
        Report friends = friend.look();
        Report own = Report.of(context);
        Report truth = Report.of(server);
        System.out.println(moment + "\n    server: " + truth.line() + "\n    host: " + own.line() + "\n    friend: " + friends.line());
        List<String> differences = friends.differences(truth, STORM_ERROR);
        Stage.check(differences.isEmpty(), moment + " the friend sees " + differences);
        differences = own.differences(truth, STORM_ERROR);
        Stage.check(differences.isEmpty(), moment + " the host sees " + differences);
    }

    /** Everybody reads the messages in the own language, whatever the other one has chosen. */
    private void readTexts() {
        String own = Chat.command(context, "dn");
        String friends = friend.ask("command dn");
        System.out.println("the host reads: " + own + "\nthe friend reads: " + friends);
        Stage.check(own.contains("Осінь"), "the host does not read Ukrainian: " + own);
        Stage.check(friends.contains("Autumn"), "the friend does not read English: " + friends);
    }

    /** Cheats are off. The friend may ask for the weather, but not change it. */
    private void obeyRights() {
        String answer = friend.ask("command dn weather clear") + "\n" + friend.ask("command dn season winter")
                + "\n" + friend.ask("command dn tornado spawn");
        Report truth = Report.of(server);
        System.out.println("without permission the friend reads: " + answer);
        Stage.check(truth.text("weather").equals("THUNDERSTORM") && truth.text("season").equals("AUTUMN") && truth.text("tornadoes").equals("0"),
                "the friend changes the weather without permission: " + truth.line());
    }

    /** In the same frost the player in a fur stays warmer than the one without. */
    private void freeze() {
        server.runCommand("dn season winter 50");
        server.runCommand("dn weather extreme_frost 1 60");
        server.runOnServer(running -> {
            ServerPlayer player = running.getPlayerList().getPlayerByName(host);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.FUR_HAT));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.FUR_COAT));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.FUR_TROUSERS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.FUR_BOOTS));
        });
        context.waitTicks(400);
        agree("in the frost");
        double dressed = Report.of(context).number("body");
        double naked = friend.look().number("body");
        System.out.println("body temperature after 20 seconds: the host in a fur " + dressed + ", the friend without " + naked);
        Stage.check(naked < -0.03, "the friend does not freeze: " + naked);
        Stage.check(dressed > naked + 0.02, "both have the same body temperature: " + dressed + " and " + naked);
    }

    /** The settings of the host apply to both, at once. The friend can read in his menu that his own ones do not. */
    private void shareSettings() {
        String before = friend.look().text("tuning");
        context.runOnClient(minecraft -> {
            CommonConfig.WIND_STRENGTH.set(1.7);
            ConfigFiles.applyCommon();
        });
        context.waitTicks(60);
        agree("after a change in the settings of the host");
        Stage.check(!friend.look().text("tuning").equals(before), "the friend has not heard of the new setting");
        context.runOnClient(minecraft -> {
            CommonConfig.WIND_STRENGTH.set(1.0);
            ConfigFiles.applyCommon();
        });
        String menu = friend.ask("menu weather");
        Stage.check(menu.contains("This server uses its own settings"), "the menu of the friend does not say whose settings apply:\n" + menu);
    }

    /** The computer of the host is overloaded, and the server falls behind. The storms of the friend must not run ahead. */
    private void bearSlowServer() {
        server.runCommand("dn season summer 50");
        server.runCommand("dn weather storm 1 60");
        context.waitTicks(60);
        agree("before the server becomes slow");
        double farthest = 0.0;
        slowness = 100;
        for (int i = 0; i < 16; i++) {
            context.waitTicks(10);
            farthest = Math.max(farthest, friend.look().stormsApart(Report.of(server)));
        }
        slowness = 0;
        System.out.println("while the server was slow, the storms of the friend were up to " + farthest + " blocks away from their place");
        Stage.check(farthest < STORM_ERROR_OF_SLOW_SERVER, "with a slow server the storms of the friend are " + farthest + " blocks away from their place");
    }

    private static void beSlow() {
        try {
            if (slowness > 0) Thread.sleep(slowness);
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        }
    }

    /** "/tick freeze" stops everything except the players. For both of them the storms have to stop as well. */
    private void stopTime() {
        server.runCommand("tick freeze");
        context.waitTicks(80);
        Report ownBefore = Report.of(context);
        Report friendsBefore = friend.look();
        Report truthBefore = Report.of(server);
        context.waitTicks(120);
        double own = Report.of(context).stormsApart(ownBefore);
        double friends = friend.look().stormsApart(friendsBefore);
        double truth = Report.of(server).stormsApart(truthBefore);
        server.runCommand("tick unfreeze");
        System.out.println("while time stood still, the storms moved " + truth + " blocks on the server, " + own + " for the host, " + friends + " for the friend");
        Stage.check(truth < 1.0 && own < 1.0 && friends < 1.0, "the storms move although time stands still");
        context.waitTicks(100);
        agree("after time went on");
    }

    /** Both see the tornado at the same place. It lifts the friend and hurts him, but he stays in the game. */
    private void meetTornado() {
        server.runCommand("dn weather clear");
        server.runCommand("gamemode creative " + host);
        // With this setting of the host they can watch it from a short distance.
        liftPlayers(false);
        meet();
        server.runCommand("dn tornado spawn ef5");
        context.waitTicks(500);
        double strength = Report.of(server).number("tornadoStrength");
        Stage.check(strength > 0.4, "after 25 seconds the tornado has only a strength of " + strength);
        toTornado(host, -66, 0);
        toTornado(Friend.NAME, -58, -3);
        context.waitTicks(40);
        Report friends = friend.look();
        Report own = Report.of(context);
        Report truth = Report.of(server);
        double friendsError = Report.distance(friends, "tornado", truth, "tornado");
        double ownError = Report.distance(own, "tornado", truth, "tornado");
        System.out.println("the tornado of the friend is " + friendsError + " blocks away from the real one, the one of the host " + ownError);
        Stage.check(friendsError < 6.0 && ownError < 6.0, "the tornado is not at the same place for both: " + friendsError + " and " + ownError);
        Stage.large(context);
        toTornado(host, -66, 0);
        toTornado(Friend.NAME, -58, -3);
        context.waitTicks(4);
        Stage.picture(context, "together-5-tornado-host");
        Stage.small(context);
        toTornado(Friend.NAME, -66, 0);
        toTornado(host, -58, 3);
        friend.ask("picture together-5-tornado-friend");
        toTornado(Friend.NAME, 4, 0);
        Report calm = friend.watch(40);
        Stage.check(calm.number("highest") < -58.0 && calm.number("weakest") > 19.0, "the tornado lifts the friend although the host has switched that off: " + calm.line());

        // For the flight nothing can hurt him.
        server.runCommand("effect give " + Friend.NAME + " minecraft:resistance 60 4 true");
        liftPlayers(true);
        toTornado(Friend.NAME, 4, 0);
        Report flight = friend.watch(260);
        System.out.println("the friend was up to " + flight.text("highest") + " high and " + flight.text("longestFlight") + " ticks in the air");
        Stage.check(flight.number("highest") > -30.0, "the tornado does not lift the friend: " + flight.text("highest"));
        Stage.check(flight.number("longestFlight") > 90.0, "the flight was too short to say whether the server throws him out: " + flight.text("longestFlight"));
        Stage.check(flight.number("weakest") > 19.0, "something hurts the friend although nothing can: " + flight.text("weakest"));
        server.runCommand("effect clear " + Friend.NAME);
        toTornado(Friend.NAME, 4, 0);
        Report hurt = friend.watch(14);
        System.out.println("in the tornado the friend has at least " + hurt.text("weakest") + " health left");
        Stage.check(hurt.number("weakest") < 19.0, "the tornado does not hurt the friend");
    }

    private void liftPlayers(boolean lift) {
        context.runOnClient(minecraft -> {
            CommonConfig.TORNADO_LIFTS_PLAYERS.set(lift);
            ConfigFiles.applyCommon();
        });
        context.waitTicks(40);
    }

    /** Puts somebody near the tornado, looking at it. */
    private void toTornado(String player, int east, int south) {
        String tornado = "@e[type=dynamicnature:tornado,limit=1]";
        server.runCommand("execute at " + tornado + " positioned ~" + east + " ~ ~" + south + " run tp " + player + " ~ ~ ~ facing entity " + tornado);
    }

    /** A few chunks away from the players the world stands still. A tornado must not stand there for ever, like a picture. */
    private void summonBehindBorder() {
        server.runCommand("gamemode creative @a");
        server.runCommand(KILL_TORNADOES);
        meet();
        server.runCommand("summon dynamicnature:tornado 104 -60 0");
        Stage.check(Report.of(server).text("tornadoes").equals("1"), "there is no tornado to begin with");
        context.waitTicks(120);
        Stage.check(Report.of(server).text("tornadoes").equals("0"), "a tornado stands where nothing moves");
    }

    /** The wind carries a tornado away from the players. At the border it has to die, not to stop. */
    private void letTornadoGo() {
        server.runCommand(KILL_TORNADOES);
        server.runCommand("dn weather strong_wind 1 60");
        meet();
        server.runOnServer(running -> {
            ServerLevel level = running.overworld();
            double angle = ServerNature.get(level).snapshot().windAt(0.0, 0.0).angle();
            TornadoSpawner.spawnAt(level, Math.cos(angle) * 60.0, Math.sin(angle) * 60.0, TornadoScale.EF2, angle, new Random(1L));
        });
        String before = "";
        int stands = 0;
        int seconds = 0;
        while (seconds < 120) {
            context.waitTicks(20);
            seconds++;
            Report truth = Report.of(server);
            if (truth.text("tornadoes").equals("0")) break;
            String now = truth.text("tornadoX") + " " + truth.text("tornadoZ") + " strength " + truth.text("tornadoStrength");
            stands = now.equals(before) ? stands + 1 : 0;
            before = now;
            Stage.check(stands < 5, "the tornado has frozen at " + now);
        }
        System.out.println("the tornado that went away was over after " + seconds + " seconds, last seen at " + before);
        Stage.check(seconds < 120, "the tornado does not end: " + before);
        server.runCommand("dn weather clear");
    }

    /** The friend is far away. A tornado he calls belongs to the place where he is. */
    private void callTornadoFarAway() {
        server.runCommand("gamemode creative @a");
        server.runCommand("tp " + host + " 0.5 -60 0.5 0 0");
        server.runCommand("tp " + Friend.NAME + " 1500 -60 0");
        context.waitTicks(100);
        for (int i = 0; i < 6; i++) {
            server.runCommand(KILL_TORNADOES);
            context.waitTicks(2);
            server.runCommand("execute as " + Friend.NAME + " at @s run dn tornado spawn ef5");
            context.waitTicks(40);
            Report truth = Report.of(server);
            Stage.check(truth.text("tornadoes").equals("1"), "the friend cannot call a tornado: " + truth.line());
            double away = Math.abs(truth.number("tornadoX") - 1500.0);
            Stage.check(away < 300.0, "the friend has called a tornado, and it appeared " + away + " blocks away from him");
            Stage.check(truth.number("tornadoTicks") > 20, "the tornado has appeared " + away + " blocks away, where nothing moves");
        }
        server.runCommand(KILL_TORNADOES);
        agree("far away from each other");
    }

    /** In the Nether there is no weather. At home everything goes on, and the friend hears of it when he comes back. */
    private void visitNether() {
        server.runCommand("gamemode spectator " + Friend.NAME);
        server.runCommand("execute in minecraft:the_nether run tp " + Friend.NAME + " 0 80 0");
        waitForDimension("minecraft:the_nether");
        Stage.check(!friend.look().is("active"), "in the Nether the friend still has the weather of the overworld");
        Stage.check(Report.of(context).is("active"), "the host has lost the weather, because the friend went away");
        server.runCommand("dn season spring 70");
        server.runCommand("dn weather heavy_rain 0.8 60");
        context.waitTicks(20);
        server.runCommand("execute in minecraft:overworld run tp " + Friend.NAME + " 0.5 -60 6.5 180 0");
        waitForDimension("minecraft:overworld");
        context.waitTicks(20);
        agree("after the visit to the Nether");
    }

    private void waitForDimension(String name) {
        for (int i = 0; i < 120; i++) {
            Report seen = friend.look();
            if (seen.has("dimension") && seen.text("dimension").equals(name) && seen.text("screen").equals("none")) return;
            context.waitTicks(20);
        }
        throw new AssertionError("the friend does not arrive in " + name + ": " + friend.look().line());
    }

    /** The friend leaves, the weather changes without him, and he comes back. */
    private void comeBack() {
        Report menu = Report.read(friend.ask("leave"));
        Stage.check(!menu.is("active"), "in the menu the friend still has the weather of the world he has left");
        context.waitFor(minecraft -> minecraft.player.connection.getOnlinePlayers().size() == 1, 400);
        server.runCommand("dn season winter 20");
        server.runCommand("dn weather blizzard 1 60");
        context.waitTicks(100);
        friend.ask("join " + address);
        context.waitTicks(20);
        agree("after coming back");
    }

    /** With cheats for everybody the friend may change the weather too. */
    private void receiveRights() {
        server.runOnServer(running -> running.getPlayerList().setAllowCommandsForAllPlayers(true));
        friend.ask("leave");
        friend.ask("join " + address);
        System.out.println("with permission the friend reads: " + friend.ask("command dn weather clear"));
        Stage.check(Report.of(server).text("weather").equals("CLEAR"), "the friend cannot change the weather although he may");
        agree("after the friend has changed the weather");
    }
}
