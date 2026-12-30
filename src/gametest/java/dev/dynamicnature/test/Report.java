package dev.dynamicnature.test;

import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.temperature.ClimateReading;
import dev.dynamicnature.tornado.TornadoEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What is going on at one moment, as one player sees it or as the server knows it. Two games compare it with each other. */
@SuppressWarnings("UnstableApiUsage")
final class Report {
    private final Map<String, String> values = new TreeMap<>();

    /** What the player at this computer sees. */
    static Report of(ClientGameTestContext context) {
        return context.computeOnClient(Report::look);
    }

    /** Follows the player at this computer for some time. Whoever is thrown out of the world fails. */
    static Report during(ClientGameTestContext context, int ticks) {
        double highest = Double.NEGATIVE_INFINITY;
        double weakest = Double.POSITIVE_INFINITY;
        int longestFlight = 0;
        int flight = 0;
        Report now = of(context);
        for (int i = 0; i < ticks; i++) {
            context.waitTick();
            now = of(context);
            Stage.check(now.is("connected"), "the player is no longer in the world: " + trouble(context));
            highest = Math.max(highest, now.number("meY"));
            weakest = Math.min(weakest, now.number("health"));
            flight = now.is("onGround") ? 0 : flight + 1;
            longestFlight = Math.max(longestFlight, flight);
        }
        now.put("highest", highest);
        now.put("weakest", weakest);
        now.put("longestFlight", longestFlight);
        return now;
    }

    /** What the game says about a lost connection. */
    static String trouble(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> minecraft.screen instanceof DisconnectedScreen
                ? minecraft.screen.getNarrationMessage().getString() : minecraft.level == null || minecraft.player == null ? "there is no world" : "");
    }

    /** What is true: the server decides about it. */
    static Report of(TestServerContext server) {
        return server.computeOnServer(running -> {
            Report report = new Report();
            report.nature(ServerNature.get(running.overworld()).snapshot());
            report.entities(running.overworld().getAllEntities(), null);
            report.put("players", running.getPlayerList().getPlayers().size());
            return report;
        });
    }

    /** Reads what {@link #toString} of the other game has written. */
    static Report read(String text) {
        Report report = new Report();
        for (String line : text.split("\n")) {
            int sign = line.indexOf('=');
            if (sign > 0) report.values.put(line.substring(0, sign), line.substring(sign + 1));
        }
        return report;
    }

    private static Report look(Minecraft minecraft) {
        Report report = new Report();
        report.put("active", ClientNature.get().isActive());
        report.put("screen", minecraft.screen == null ? "none" : minecraft.screen.getClass().getSimpleName());
        report.put("connected", minecraft.level != null && minecraft.player != null);
        if (minecraft.level == null || minecraft.player == null) return report;

        report.nature(ClientNature.get().snapshot());
        report.entities(minecraft.level.entitiesForRendering(), minecraft.player);
        report.put("players", minecraft.player.connection.getOnlinePlayers().size());
        report.put("dimension", minecraft.level.dimension().identifier());
        ClimateReading climate = ClientNature.get().climate();
        report.put("celsius", climate.celsius());
        report.put("body", climate.body());
        report.put("health", minecraft.player.getHealth());
        report.put("onGround", minecraft.player.onGround());
        report.place("me", minecraft.player.position());
        return report;
    }

    private void nature(NatureSnapshot nature) {
        put("season", nature.date().season());
        put("calendar", nature.seasonTicks());
        put("weather", nature.weather().type());
        put("intensity", nature.weather().intensity());
        put("windEast", Math.cos(nature.air().windAngle()) * nature.air().windSpeed());
        put("windSouth", Math.sin(nature.air().windAngle()) * nature.air().windSpeed());
        // Over the network these numbers are a little shorter.
        put("tuning", String.format(Locale.ROOT, "storms %.2f, wind %.2f, pushes %s, lifts %s", nature.tuning().stormIntensity(),
                nature.tuning().wind(), nature.tuning().windMovesPlayers(), nature.tuning().tornadoLiftPlayers()));
        put("storms", nature.storms().stream().map(StormCell::id).sorted().map(String::valueOf).collect(Collectors.joining(",")));
        for (StormCell storm : nature.storms()) place("storm" + storm.id(), new Vec3(storm.x(), 0.0, storm.z()));
    }

    private void entities(Iterable<Entity> entities, Player me) {
        int tornadoes = 0;
        for (Entity entity : entities) {
            if (entity instanceof TornadoEntity tornado) {
                tornadoes++;
                place("tornado", tornado.position());
                put("tornadoStrength", tornado.strength());
                put("tornadoScale", tornado.scale());
                put("tornadoTicks", tornado.tickCount);
            } else if (entity instanceof Player other && other != me) {
                place("other", other.position());
            }
        }
        put("tornadoes", tornadoes);
    }

    void put(String name, Object value) {
        values.put(name, value instanceof Double || value instanceof Float ? String.format(Locale.ROOT, "%.3f", value) : String.valueOf(value));
    }

    private void place(String name, Vec3 position) {
        put(name + "X", position.x);
        put(name + "Y", position.y);
        put(name + "Z", position.z);
    }

    boolean has(String name) {
        return values.containsKey(name);
    }

    String text(String name) {
        String value = values.get(name);
        Stage.check(value != null, "nobody has seen " + name + ": " + this);
        return value;
    }

    double number(String name) {
        return Double.parseDouble(text(name));
    }

    boolean is(String name) {
        return Boolean.parseBoolean(text(name));
    }

    /** Horizontal distance between two places, each of them named without the last letter. */
    static double distance(Report one, String place, Report two, String otherPlace) {
        return Math.hypot(one.number(place + "X") - two.number(otherPlace + "X"), one.number(place + "Z") - two.number(otherPlace + "Z"));
    }

    /** What the other report says differently about seasons and weather, or an empty list. */
    List<String> differences(Report truth, double blocks) {
        List<String> found = new ArrayList<>();
        for (String name : List.of("players", "season", "weather", "tuning", "storms")) {
            if (!text(name).equals(truth.text(name))) found.add(name + " " + text(name) + " instead of " + truth.text(name));
        }
        if (Math.abs(number("calendar") - truth.number("calendar")) > 300) found.add("calendar " + text("calendar") + " instead of " + truth.text("calendar"));
        if (Math.abs(number("intensity") - truth.number("intensity")) > 0.02) found.add("intensity " + text("intensity") + " instead of " + truth.text("intensity"));
        double wind = Math.hypot(number("windEast") - truth.number("windEast"), number("windSouth") - truth.number("windSouth"));
        if (wind > 2.5) found.add("wind that differs by " + wind);
        double storms = stormsApart(truth);
        if (storms > blocks) found.add("a storm " + storms + " blocks away from its place");
        return found;
    }

    /** The largest distance between a storm here and the same storm there. */
    double stormsApart(Report truth) {
        double most = 0.0;
        for (String id : text("storms").split(",")) {
            if (!id.isEmpty() && truth.has("storm" + id + "X")) most = Math.max(most, distance(this, "storm" + id, truth, "storm" + id));
        }
        return most;
    }

    @Override
    public String toString() {
        return values.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue()).collect(Collectors.joining("\n"));
    }

    /** Everything in one line, for the log. */
    String line() {
        return toString().replace('\n', ' ');
    }
}
