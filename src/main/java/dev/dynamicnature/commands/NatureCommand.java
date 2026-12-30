package dev.dynamicnature.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.localization.Messages;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.tornado.TornadoRules;
import dev.dynamicnature.tornado.TornadoScale;
import dev.dynamicnature.tornado.TornadoSpawner;
import dev.dynamicnature.weather.WeatherType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The command {@code /dn}.
 *
 * <p>Everybody may look at date, weather and temperature. Changing something needs the permission of a game master,
 * reloading the settings that of an administrator.</p>
 */
public final class NatureCommand {
    private static final double USUAL_INTENSITY = 0.7;
    private static final double TYPICAL_DURATION = 0.0;

    private NatureCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("dn")
                .executes(context -> showStatus(context.getSource()))
                .then(weather())
                .then(season())
                .then(tornado())
                .then(Commands.literal("temperature").executes(context -> showTemperature(context.getSource())))
                .then(Commands.literal("reload")
                        .requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                        .executes(context -> reload(context.getSource()))));
    }

    /** All names that can follow {@code /dn weather}: the short ones from daily life and every single type. */
    private static Map<String, WeatherType> weatherNames() {
        Map<String, WeatherType> names = new LinkedHashMap<>();
        names.put("clear", WeatherType.CLEAR);
        names.put("rain", WeatherType.HEAVY_RAIN);
        names.put("storm", WeatherType.THUNDERSTORM);
        names.put("snow", WeatherType.SNOWFALL);
        for (WeatherType type : WeatherType.values()) names.putIfAbsent(type.id(), type);
        return names;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> weather() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("weather")
                .executes(context -> showStatus(context.getSource()));
        weatherNames().forEach((name, type) -> root.then(Commands.literal(name)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> setWeather(context.getSource(), type, USUAL_INTENSITY, TYPICAL_DURATION))
                .then(Commands.argument("intensity", DoubleArgumentType.doubleArg(0.0, 1.0))
                        .executes(context -> setWeather(context.getSource(), type,
                                DoubleArgumentType.getDouble(context, "intensity"), TYPICAL_DURATION))
                        .then(Commands.argument("minutes", DoubleArgumentType.doubleArg(0.5, 240.0))
                                .executes(context -> setWeather(context.getSource(), type,
                                        DoubleArgumentType.getDouble(context, "intensity"),
                                        DoubleArgumentType.getDouble(context, "minutes")))))));
        return root;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> season() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("season")
                .executes(context -> showDate(context.getSource()));
        for (Season season : Season.values()) {
            root.then(Commands.literal(season.id())
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .executes(context -> setSeason(context.getSource(), season, 50))
                    .then(Commands.argument("percent", IntegerArgumentType.integer(0, 99))
                            .executes(context -> setSeason(context.getSource(), season, IntegerArgumentType.getInteger(context, "percent")))));
        }
        return root;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tornado() {
        LiteralArgumentBuilder<CommandSourceStack> spawn = Commands.literal("spawn")
                .executes(context -> spawnTornado(context.getSource(), null));
        for (TornadoScale scale : TornadoScale.values()) {
            spawn.then(Commands.literal(scale.id()).executes(context -> spawnTornado(context.getSource(), scale)));
        }
        return Commands.literal("tornado")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(spawn)
                .then(Commands.literal("clear").executes(context -> clearTornadoes(context.getSource())));
    }

    private static @Nullable ServerNature natureOrComplain(CommandSourceStack source) {
        ServerNature nature = ServerNature.get(source.getLevel());
        if (nature == null) source.sendFailure(Messages.inactiveHere());
        return nature;
    }

    private static int showStatus(CommandSourceStack source) {
        ServerNature nature = natureOrComplain(source);
        if (nature == null) return 0;
        show(source, Messages.status(nature, nature.weatherAt(source.getLevel(), BlockPos.containing(source.getPosition()))));
        return 1;
    }

    private static int showDate(CommandSourceStack source) {
        ServerNature nature = natureOrComplain(source);
        if (nature == null) return 0;
        show(source, List.of(Messages.date(nature.snapshot().date())));
        return nature.snapshot().date().season().ordinal() + 1;
    }

    private static int showTemperature(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (natureOrComplain(source) == null) return 0;
        show(source, Messages.temperature(player));
        return 1;
    }

    private static int setWeather(CommandSourceStack source, WeatherType type, double intensity, double minutes) {
        ServerNature nature = natureOrComplain(source);
        if (nature == null) return 0;
        nature.forceWeather(type, intensity, minutes, NatureSettings.get());
        if (type == WeatherType.TORNADO) spawnTornado(source, null);
        source.sendSuccess(() -> Messages.text("weather_set", Messages.weather(type)), true);
        return 1;
    }

    private static int setSeason(CommandSourceStack source, Season season, int percent) {
        ServerNature nature = natureOrComplain(source);
        if (nature == null) return 0;
        nature.moveTo(season, percent / 100.0);
        source.sendSuccess(() -> Messages.text("season_set", Messages.date(nature.snapshot().date())), true);
        return 1;
    }

    private static int spawnTornado(CommandSourceStack source, @Nullable TornadoScale scale) {
        ServerNature nature = natureOrComplain(source);
        if (nature == null) return 0;
        TornadoRules rules = NatureSettings.get().tornado();
        // Whoever calls a tornado wants to see it. A command block or the console has no eyes, so chance decides there.
        ServerPlayer caller = source.getPlayer();
        Optional<TornadoEntity> tornado = caller != null && caller.level() == source.getLevel()
                ? TornadoSpawner.spawnNear(caller, nature.snapshot(), rules, scale, nature.random())
                : TornadoSpawner.spawnSomewhere(source.getLevel(), nature.snapshot(), rules, scale, nature.random());
        if (tornado.isEmpty()) {
            source.sendFailure(Messages.text("tornado_failed"));
            return 0;
        }
        TornadoEntity spawned = tornado.get();
        source.sendSuccess(() -> Messages.text("tornado_spawned", spawned.scale().name(), spawned.getBlockX(), spawned.getBlockZ()), true);
        return 1;
    }

    private static int clearTornadoes(CommandSourceStack source) {
        int count = TornadoSpawner.dissipateAll(source.getLevel());
        source.sendSuccess(() -> Messages.text("tornado_cleared", count), true);
        return count;
    }

    private static int reload(CommandSourceStack source) {
        if (!ConfigFiles.reloadCommon()) {
            source.sendFailure(Messages.text("reload_failed"));
            return 0;
        }
        ServerNature nature = ServerNature.get(source.getLevel());
        if (nature != null) nature.synchronize();
        source.sendSuccess(() -> Messages.text("reloaded"), true);
        return 1;
    }

    private static void show(CommandSourceStack source, List<? extends Component> lines) {
        for (Component line : lines) source.sendSuccess(() -> line, false);
    }
}
