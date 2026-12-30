package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.configuration.gui.NatureConfigScreen;
import dev.dynamicnature.rendering.ClientNature;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * The second player. He sits in a game of his own, which is started with the same command as this one.
 *
 * <p>Both games talk through small files in a folder: the first one asks, the second one does it and answers.</p>
 */
@SuppressWarnings("UnstableApiUsage")
final class Friend implements AutoCloseable {
    static final String NAME = "Friend";
    /** Names the folder with the files. Only the second game has this setting. */
    private static final String TELEPHONE = "dynamicnature.telephone";
    private static final String TROUBLE = "trouble: ";
    private static final long SECONDS_TO_ANSWER = 300;

    private final ClientGameTestContext context;
    private final Path telephone;
    private final Path log;
    private final Process game;
    private int calls;

    private Friend(ClientGameTestContext context, Path telephone, Path log, Process game) {
        this.context = context;
        this.telephone = telephone;
        this.log = log;
        this.game = game;
    }

    // ---- in the first game ----

    /** Starts the second game. */
    static Friend invite(ClientGameTestContext context) {
        try {
            Path home = Files.createDirectories(Path.of("friend").toAbsolutePath());
            Path telephone = Files.createTempDirectory(home, "telephone");
            Path log = home.resolve("friend.log");
            // Linux keeps the command of every program in this file, with a zero after each word.
            List<String> command = new ArrayList<>(List.of(Files.readString(Path.of("/proc/self/cmdline")).split("\0")));
            int folder = command.indexOf("--gameDir");
            if (folder >= 0) command.subList(folder, folder + 2).clear();
            command.addAll(List.of("--gameDir", home.toString(), "--username", NAME));
            command.add(1, "-D" + TELEPHONE + "=" + telephone);
            Process game = new ProcessBuilder(command).directory(home.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            return new Friend(context, telephone, log, game);
        } catch (IOException problem) {
            throw new UncheckedIOException(problem);
        }
    }

    /** Asks for something and waits until it is done. Meanwhile the own game goes on. */
    String ask(String words) {
        calls++;
        Path answer = telephone.resolve(calls + ".answer");
        write(telephone.resolve(calls + ".question"), words);
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(SECONDS_TO_ANSWER);
        while (!Files.exists(answer)) {
            Stage.check(game.isAlive(), "the game of the friend is over, he was asked to " + words);
            Stage.check(System.nanoTime() < end, "the friend does not answer to " + words);
            context.waitTick();
        }
        String text = read(answer);
        Stage.check(!text.startsWith(TROUBLE), "the friend cannot " + words + ", " + text);
        return text;
    }

    Report look() {
        return Report.read(ask("look"));
    }

    /** Watches what happens to him for some time. */
    Report watch(int ticks) {
        return Report.read(ask("watch " + ticks));
    }

    /** Says goodbye and looks at what the second game has complained about. */
    void sendHome() {
        write(telephone.resolve(++calls + ".question"), "goodbye");
        try {
            for (int i = 0; i < 1200 && game.isAlive(); i++) context.waitTick();
            Stage.check(!game.isAlive(), "the game of the friend does not end");
            Stage.check(game.exitValue() == 0, "the game of the friend has ended with " + game.exitValue());
            List<String> complaints = Files.readAllLines(log).stream().filter(line -> line.contains("/ERROR]") || line.contains("/FATAL]")).toList();
            complaints.forEach(line -> System.out.println("in the log of the friend: " + line));
            Stage.check(complaints.stream().noneMatch(line -> line.toLowerCase().contains("dynamic")), "the mod has complained in the game of the friend");
        } catch (IOException problem) {
            throw new UncheckedIOException(problem);
        }
    }

    /** Whatever has happened, no game stays behind. */
    @Override
    public void close() {
        game.destroyForcibly();
    }

    // ---- in the second game ----

    /** Whether this is the second game. */
    static boolean isMe() {
        return System.getProperty(TELEPHONE) != null;
    }

    /** Does what the first game asks for, until it says goodbye. */
    static void play(ClientGameTestContext context) {
        Path telephone = Path.of(System.getProperty(TELEPHONE));
        Stage.settings(context, 6);
        Stage.shaders(context, SceneQuality.OFF);
        for (int call = 1; ; call++) {
            Path question = telephone.resolve(call + ".question");
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(SECONDS_TO_ANSWER);
            while (!Files.exists(question)) {
                Stage.check(System.nanoTime() < end, "nobody asks the friend for anything any more");
                context.waitTick();
            }
            String words = read(question);
            System.out.println("the friend is asked to " + words);
            if (words.equals("goodbye")) break;
            String answer;
            try {
                answer = answer(context, words);
            } catch (AssertionError | RuntimeException problem) {
                problem.printStackTrace(System.out);
                answer = TROUBLE + problem;
            }
            write(telephone.resolve(call + ".answer"), answer);
        }
        if (context.computeOnClient(minecraft -> minecraft.level != null)) leave(context);
    }

    private static String answer(ClientGameTestContext context, String words) {
        String verb = words.split(" ")[0];
        String rest = words.substring(verb.length()).strip();
        return switch (verb) {
            case "join" -> join(context, rest);
            case "leave" -> leave(context);
            case "look" -> Report.of(context).toString();
            case "watch" -> Report.during(context, Integer.parseInt(rest)).toString();
            case "command" -> Chat.command(context, rest);
            case "menu" -> menu(context, rest);
            case "picture" -> picture(context, rest);
            case "live" -> live(context);
            default -> throw new AssertionError("nobody knows what this means: " + words);
        };
    }

    /** Joins the world like with "Direct Connection". Answers with the number of ticks until the weather was known. */
    private static String join(ClientGameTestContext context, String address) {
        context.runOnClient(minecraft -> ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address),
                new ServerData("the world of my friend", address, ServerData.Type.OTHER), false, null));
        context.waitFor(minecraft -> minecraft.screen instanceof DisconnectedScreen
                || minecraft.level != null && minecraft.player != null && !(minecraft.screen instanceof LevelLoadingScreen), Stage.PATIENCE);
        String trouble = Report.trouble(context);
        Stage.check(trouble.isEmpty(), "he cannot join: " + trouble);
        int ticks = 0;
        while (ticks < 600 && !context.computeOnClient(minecraft -> ClientNature.get().isActive())) {
            context.waitTick();
            ticks++;
        }
        return String.valueOf(ticks);
    }

    private static String leave(ClientGameTestContext context) {
        context.setScreen(() -> new PauseScreen(true));
        context.waitTicks(2);
        context.clickScreenButton("menu.disconnect");
        context.waitFor(minecraft -> minecraft.level == null, 600);
        context.setScreen(TitleScreen::new);
        context.waitTicks(5);
        return Report.of(context).toString();
    }

    /** Opens a page of the settings and answers with all its texts. */
    private static String menu(ClientGameTestContext context, String page) {
        context.setScreen(() -> new NatureConfigScreen(null));
        context.waitTicks(2);
        Stage.press(context, "config.dynamicnature.page." + page);
        context.waitTicks(2);
        String texts = Stage.texts(context);
        picture(context, "friend-menu");
        context.setScreen(() -> null);
        return texts;
    }

    private static String picture(ClientGameTestContext context, String name) {
        Stage.large(context);
        context.waitTicks(20);
        Stage.picture(context, name);
        Stage.small(context);
        return "done";
    }

    /** Comes back to life if something has killed him. */
    private static String live(ClientGameTestContext context) {
        if (context.computeOnClient(minecraft -> minecraft.player.isDeadOrDying())) {
            context.runOnClient(minecraft -> minecraft.player.respawn());
            context.waitFor(minecraft -> minecraft.player != null && minecraft.player.isAlive(), 200);
        }
        context.setScreen(() -> null);
        return "done";
    }

    // ---- both ----

    /** The other game must never see a half-written file. */
    private static void write(Path file, String text) {
        try {
            Path draft = file.resolveSibling(file.getFileName() + ".draft");
            Files.writeString(draft, text);
            Files.move(draft, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException problem) {
            throw new UncheckedIOException(problem);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException problem) {
            throw new UncheckedIOException(problem);
        }
    }
}
