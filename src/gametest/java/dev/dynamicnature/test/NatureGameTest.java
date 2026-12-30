package dev.dynamicnature.test;

import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.environment.SeasonalGrowth;
import dev.dynamicnature.registry.ModEntities;
import dev.dynamicnature.registry.ModTags;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.weather.WeatherType;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Checks the server side of the mod inside the real game, without players. */
public class NatureGameTest {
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

    @GameTest
    public void commandsAnswer(GameTestHelper helper) {
        ServerNature nature = ServerNature.get(helper.getLevel());
        helper.assertTrue(nature != null, "the mod is not active in the overworld");
        expect(helper, "dn", "year");
        expect(helper, "dn season autumn", "Autumn");
        expect(helper, "dn season winter 40", "Winter, day 7 of 16");
        helper.assertTrue(nature.snapshot().date().season() == Season.WINTER, "it is not winter");
        expect(helper, "dn weather blizzard 1 30", "Blizzard");
        helper.assertTrue(nature.snapshot().weather().type() == WeatherType.BLIZZARD, "there is no blizzard");
        expect(helper, "dn weather", "100 %");
        expect(helper, "dn weather clear", "Clear");
        expect(helper, "dn weather nonsense", "Incorrect argument");
        expect(helper, "dn tornado clear", "0");
        expect(helper, "dn reload", "settings");
        expect(helper, "dn season spring", "Spring");
        helper.succeed();
    }

    /** Rain in winter must fall as snow. Crops, animals and other mods ask Minecraft for this. */
    @GameTest
    public void theSeasonDecidesBetweenRainAndSnow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerNature nature = ServerNature.get(level);
        BlockPos sky = helper.absolutePos(BlockPos.ZERO).atY(level.getMaxY() - 40);
        run(level, "dn season winter 50");
        run(level, "dn weather blizzard 1 30");
        level.setRainLevel(1.0F);
        Biome.Precipitation winter = level.precipitationAt(sky);
        run(level, "dn season summer 50");
        run(level, "dn weather rain 1 30");
        level.setRainLevel(1.0F);
        Biome.Precipitation summer = level.precipitationAt(sky);
        System.out.println("winter: " + winter + ", summer: " + summer + ", " + nature.snapshot().weather());
        run(level, "dn weather clear");
        run(level, "dn season spring 50");
        helper.assertTrue(winter == Biome.Precipitation.SNOW, "in winter it is " + winter);
        helper.succeed();
    }

    @GameTest
    public void plantsWaitForSpring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 60, 0));
        run(level, "dn season winter 50");
        run(level, "dn weather extreme_frost 1 30");
        int waiting = 0;
        int stones = 0;
        for (int i = 0; i < 100; i++) {
            if (SeasonalGrowth.hasToWait(level, pos, Blocks.WHEAT.defaultBlockState())) waiting++;
            if (SeasonalGrowth.hasToWait(level, pos, Blocks.STONE.defaultBlockState())) stones++;
        }
        run(level, "dn season spring 80");
        run(level, "dn weather clear");
        int spring = 0;
        for (int i = 0; i < 100; i++) {
            if (SeasonalGrowth.hasToWait(level, pos, Blocks.WHEAT.defaultBlockState())) spring++;
        }
        System.out.println("wheat waits " + waiting + " of 100 times in frost, " + spring + " times in spring");
        helper.assertTrue(waiting > 90, "wheat waits only " + waiting + " of 100 times in frost");
        helper.assertTrue(stones == 0, "stones do not grow");
        helper.assertTrue(spring < waiting, "wheat does not grow better in spring");
        helper.succeed();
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

    /** Lets a tornado live for a while and looks whether it moves and becomes strong. */
    @GameTest(maxTicks = 700)
    public void aTornadoLivesAndDies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        run(level, "summon dynamicnature:tornado " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        helper.runAfterDelay(400, () -> {
            var tornadoes = level.getEntities(ModEntities.TORNADO, tornado -> !tornado.isRemoved());
            helper.assertFalse(tornadoes.isEmpty(), "the tornado has vanished");
            var tornado = tornadoes.getFirst();
            System.out.println("tornado after 20 seconds: " + tornado.scale() + ", strength " + tornado.strength() + ", at " + tornado.position());
            helper.assertTrue(tornado.strength() > 0.05, "the tornado stays weak: " + tornado.strength());
            run(level, "dn tornado clear");
            tornadoes.forEach(Entity::discard);
            helper.succeed();
        });
    }
}
