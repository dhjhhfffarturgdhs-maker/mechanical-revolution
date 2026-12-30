package dev.dynamicnature.configuration;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.text.ParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** Connects the two config files with the settings objects. */
public final class ConfigFiles {
    /** Ticks between two looks at the disk. A file that was edited while the game runs is read within two seconds. */
    public static final int CHECK_INTERVAL = 40;

    private static final Logger LOGGER = LogUtils.getLogger();

    private ConfigFiles() {}

    /** Called once at startup, on every computer. */
    public static void loadCommon() {
        load(CommonConfig.FILE, "dynamicnature-common.toml");
        applyCommon();
    }

    /** Called once at startup, only on computers with a screen. */
    public static void loadClient() {
        load(ClientConfig.FILE, "dynamicnature-client.toml");
        applyClient();
    }

    private static void load(ConfigFile file, String name) {
        file.load(FabricLoader.getInstance().getConfigDir().resolve(name));
    }

    /** Makes new values from {@link CommonConfig} take effect. */
    public static void applyCommon() {
        NatureSettings.set(CommonConfig.read());
    }

    /** Makes new values from {@link ClientConfig} take effect. */
    public static void applyClient() {
        ClientSettings.set(ClientConfig.read());
    }

    /** Switches the built-in shaders on or off, and remembers it for the next start of the game. */
    public static void chooseSceneQuality(SceneQuality quality) {
        ClientConfig.SCENE_QUALITY.set(quality);
        ClientConfig.FILE.save();
        applyClient();
    }

    /** Reads the common file again if somebody has edited it. */
    public static void checkCommon() {
        if (CommonConfig.FILE.isEdited()) reloadCommon();
    }

    /** Reads the client file again if somebody has edited it. */
    public static void checkClient() {
        if (ClientConfig.FILE.isEdited() && reload(ClientConfig.FILE)) applyClient();
    }

    /**
     * Reads the common file from the disk again. Used by {@code /dn reload}.
     *
     * @return {@code false} if the file cannot be read; the old settings then stay active
     */
    public static boolean reloadCommon() {
        if (!reload(CommonConfig.FILE)) return false;
        applyCommon();
        return true;
    }

    private static boolean reload(ConfigFile file) {
        try {
            file.reload();
            return true;
        } catch (IOException | ParseException problem) {
            LOGGER.error("The settings were not changed, because the file cannot be read: {}", problem.getMessage());
            return false;
        }
    }
}
