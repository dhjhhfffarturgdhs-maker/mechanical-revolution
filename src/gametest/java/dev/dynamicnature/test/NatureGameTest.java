package dev.dynamicnature.test;

import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.environment.SeasonalGrowth;
import dev.dynamicnature.registry.ModEntities;
import dev.dynamicnature.registry.ModTags;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.weather.WeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Checks the server side of the mod inside the real game, without players. */
public class NatureGameTest {
    /** Without a window the server needs only a fraction of a millisecond for each of them, and chunks do not get ready faster. */
    private static final int MANY_TICKS = 200_000;

    /** Runs a command like the console of a server and collects everything it answers. */
    private static String run(ServerLevel level, String command) {
        List<String> answers = new ArrayList<>();
        CommandSource listener = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                answers.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = level.getServer().createCommandSourceStack().withSource(listener);
        level.getServer().getCommands().performPrefixedCommand(source, command);
        return String.join("\n", answers);
    }

    private static void expect(GameTestHelper helper, String command, String answer) {
        String given = run(helper.getLevel(), command);
        System.out.println("/" + command + "  ->  " + given.replace("\n", " | "));
        helper.assertTrue(given.contains(answer), "/" + command + " answers \"" + given + "\" and not \"" + answer + "\"");
    }

    /**
     * Goes through a year on the server. Weather changes slowly, so there is a pause after each command. All of this is one
     * test, because there is only one weather in the world and tests run at the same time. Those with another environment run
     * later: a command of this test lets every tornado in the world die.
     */
    @GameTest(maxTicks = MANY_TICKS, skyAccess = true, environment = "dynamicnature_test:alone")
    public void aYearOnTheServer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerNature nature = ServerNature.get(level);
        helper.assertTrue(nature != null, "the mod is not active in the overworld");
        BlockPos field = helper.absolutePos(new BlockPos(1, 3, 1));
        TornadoEntity tornado = ModEntities.TORNADO.create(level, EntitySpawnReason.EVENT);
        helper.assertTrue(tornado != null, "there is no tornado");
        Vec3 start = helper.absolutePos(BlockPos.ZERO).getCenter();
        long[] yearBefore = new long[1];
        makeRoom(level, start);
        helper.startSequence()
                .thenExecute(() -> commands(helper, nature))
                .thenExecute(() -> {
                    run(level, "dn season winter 50");
                    run(level, "dn weather blizzard 1 60");
                })
                .thenIdle(1300)
                .thenExecute(() -> {
                    Biome.Precipitation falls = level.precipitationAt(field);
                    int waits = waits(level, field);
                    System.out.println("winter: " + falls + ", wheat waits " + waits + " of 200 times, " + nature.weatherAt(level, field));
                    helper.assertTrue(falls == Biome.Precipitation.SNOW, "in winter there is " + falls);
                    helper.assertTrue(waits > 190, "in winter wheat waits only " + waits + " of 200 times");
                    run(level, "dn season summer 50");
                    run(level, "dn weather rain 1 60");
                })
                .thenIdle(1300)
                .thenExecute(() -> {
                    Biome.Precipitation falls = level.precipitationAt(field);
                    int waits = waits(level, field);
                    System.out.println("summer: " + falls + ", wheat waits " + waits + " of 200 times, " + nature.weatherAt(level, field));
                    helper.assertTrue(falls == Biome.Precipitation.RAIN, "in summer there is " + falls);
                    helper.assertTrue(waits < 60, "in summer wheat waits " + waits + " of 200 times");
                })
                .thenWaitUntil(() -> helper.assertTrue(hasRoom(level, start), "the chunks around the tornado are not ready"))
                .thenExecute(() -> {
                    run(level, "dn weather clear");
                    run(level, "dn season spring 50");
                    begin(helper, tornado, start);
                    yearBefore[0] = nature.snapshot().seasonTicks();
                    run(level, "time add 5d");
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    double days = (nature.snapshot().seasonTicks() - yearBefore[0]) / 24000.0;
                    System.out.println("/time add 5d moves the year by " + days + " days, now it is " + nature.snapshot().date());
                    helper.assertTrue(days >= 5.0 && days < 5.1, "/time add 5d moves the year by " + days + " days");
                    double way = tornado.position().distanceTo(start);
                    System.out.println("tornado after 5 seconds: " + tornado.scale() + ", strength " + tornado.strength() + ", moved " + way + " blocks");
                    helper.assertTrue(tornado.tickCount > 50 && !tornado.isRemoved(), "the tornado does not live: " + tornado.tickCount);
                    helper.assertTrue(tornado.strength() > 0.0, "the tornado stays weak");
                    helper.assertTrue(way > 1.0, "the tornado does not move");
                    tornado.discard();
                })
                .thenSucceed();
    }

    /** The command of Minecraft must put a tornado where the player wants it. */
    @GameTest(maxTicks = MANY_TICKS)
    public void aSummonedTornadoStaysAtItsPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 place = helper.absolutePos(new BlockPos(2, 0, 2)).getCenter();
        makeRoom(level, place);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hasRoom(level, place), "the chunks around the tornado are not ready"))
                .thenExecute(() -> expect(helper, String.format(Locale.ROOT, "summon dynamicnature:tornado %.1f %.1f %.1f", place.x, place.y, place.z), "Summoned"))
                .thenIdle(20)
                .thenExecute(() -> {
                    var found = level.getEntities(ModEntities.TORNADO, one -> !one.isRemoved() && one.position().distanceTo(place) < 8.0);
                    System.out.println("summoned at " + place + ", found " + found.size() + " there");
                    helper.assertTrue(!found.isEmpty(), "the summoned tornado is not at its place");
                    found.forEach(TornadoEntity::discard);
                })
                .thenSucceed();
    }

    /**
     * Without players only the chunk of the test moves. A tornado needs the chunks around it as well, or it dies at the border.
     * They stay like this, because some of them belong to other tests.
     */
    private static void makeRoom(ServerLevel level, Vec3 middle) {
        chunksAround(middle).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
    }

    private static boolean hasRoom(ServerLevel level, Vec3 middle) {
        return chunksAround(middle).allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()));
    }

    private static Stream<ChunkPos> chunksAround(Vec3 middle) {
        return ChunkPos.rangeClosed(new ChunkPos(BlockPos.containing(middle)), 2);
    }

    private static void begin(GameTestHelper helper, TornadoEntity tornado, Vec3 start) {
        tornado.snapTo(start.x, start.y, start.z);
        helper.assertTrue(helper.getLevel().addFreshEntity(tornado), "the world does not accept the tornado");
    }

    private static void commands(GameTestHelper helper, ServerNature nature) {
        expect(helper, "dn", "year");
        expect(helper, "dn season autumn", "Autumn");
        expect(helper, "dn season winter 40", "Winter, day 7 of 16");
        helper.assertTrue(nature.snapshot().date().season() == Season.WINTER, "it is not winter");
        expect(helper, "dn weather blizzard 1 30", "Blizzard");
        helper.assertTrue(nature.snapshot().weather().type() == WeatherType.BLIZZARD, "there is no blizzard");
        expect(helper, "dn weather", "100 %");
        expect(helper, "dn weather clear", "Clear");
        expect(helper, "dn weather nonsense", "Incorrect argument");
        expect(helper, "dn tornado clear", "dissolving");
        expect(helper, "dn reload", "settings");
        expect(helper, "dn season spring", "Spring");
    }

    /** How often a plant has to wait out of 200 chances to grow. */
    private static int waits(ServerLevel level, BlockPos pos) {
        int waits = 0;
        for (int i = 0; i < 200; i++) {
            if (SeasonalGrowth.hasToWait(level, pos, Blocks.WHEAT.defaultBlockState())) waits++;
            if (SeasonalGrowth.hasToWait(level, pos, Blocks.STONE.defaultBlockState())) throw new AssertionError("stones do not grow");
        }
        return waits;
    }

    /** The game skips recipes it cannot read and only mentions it in the log. This makes such mistakes visible. */
    @GameTest
    public void everyDataFileIsAccepted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (Identifier file : files(level, "recipe")) {
            found++;
            Identifier id = DynamicNature.id(name(file, "recipe"));
            if (level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, id)).isEmpty()) missing.add("recipe " + id);
        }
        for (Identifier file : files(level, "advancement")) {
            found++;
            Identifier id = DynamicNature.id(name(file, "advancement"));
            if (level.getServer().getAdvancements().get(id) == null) missing.add("advancement " + id);
        }
        for (Identifier file : files(level, "damage_type")) {
            found++;
            Identifier id = DynamicNature.id(name(file, "damage_type"));
            if (level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).get(ResourceKey.create(Registries.DAMAGE_TYPE, id)).isEmpty()) missing.add("damage type " + id);
        }
        helper.assertTrue(missing.isEmpty(), "rejected: " + missing);
        helper.assertTrue(found >= 14, "only " + found + " files found");

        for (TagKey<Block> tag : List.of(ModTags.HEAT_SOURCES, ModTags.COLD_SOURCES, ModTags.TORNADO_PROOF, ModTags.TORN_BY_WIND, ModTags.SEASONAL_GROWTH)) {
            helper.assertTrue(BuiltInRegistries.BLOCK.getTagOrEmpty(tag).iterator().hasNext(), tag + " is empty");
        }
        for (TagKey<Item> tag : List.of(ModTags.WARM_CLOTHING, ModTags.LIGHT_WARM_CLOTHING, ModTags.COOL_CLOTHING, ModTags.REFRESHING, ModTags.WARMING)) {
            helper.assertTrue(BuiltInRegistries.ITEM.getTagOrEmpty(tag).iterator().hasNext(), tag + " is empty");
        }
        helper.succeed();
    }

    private static List<Identifier> files(ServerLevel level, String folder) {
        return List.copyOf(level.getServer().getResourceManager().listResources(folder, id -> id.getNamespace().equals(DynamicNature.MOD_ID)).keySet());
    }

    private static String name(Identifier file, String folder) {
        return file.getPath().substring(folder.length() + 1, file.getPath().length() - ".json".length());
    }
}
