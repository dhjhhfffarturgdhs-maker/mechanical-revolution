package dev.dynamicnature.rendering;

import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.localization.Messages;
import dev.dynamicnature.seasons.SeasonDate;
import dev.dynamicnature.temperature.BodyTemperature;
import dev.dynamicnature.temperature.ClimateReading;
import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.WeatherSample;
import dev.dynamicnature.weather.WeatherType;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The display with thermometer, weather, wind and date, the frost at the edge of the screen, and the storm warning.
 */
public final class NatureHud {
    private static final int LINE = 12;
    private static final int PADDING = 5;
    private static final int ICON = 10;
    private static final int GAUGE_WIDTH = 44;
    private static final int TEXT = 0xFFF2F4F6;
    private static final int SOFT_TEXT = 0xFFB4BCC4;
    private static final int BACKGROUND = 0x78101418;
    private static final int ALERT_TICKS = 120;

    private static final Identifier FROST = Identifier.withDefaultNamespace("textures/misc/powder_snow_outline.png");

    private static WeatherType lastType = WeatherType.CLEAR;
    /** The weather that is being warned about; the current weather may already be another one. */
    private static WeatherType alertType = WeatherType.CLEAR;
    private static int alertTicks;
    private static boolean hidden;

    private NatureHud() {}

    static void toggle() {
        hidden = !hidden;
    }

    /** Notices when dangerous weather begins. */
    static void tick() {
        if (alertTicks > 0) alertTicks--;
        WeatherType type = ClientNature.get().sample().type();
        if (type == lastType) return;
        lastType = type;
        if (type.extreme() && ClientNature.get().isActive()) {
            alertType = type;
            alertTicks = ALERT_TICKS;
        }
    }

    static void reset() {
        lastType = WeatherType.CLEAR;
        alertTicks = 0;
    }

    /** The panel in the corner. */
    public static void renderPanel(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientNature nature = ClientNature.get();
        if (minecraft.options.hideGui || minecraft.player == null || !nature.isActive()) return;
        ClientSettings settings = ClientSettings.get();
        int bottom = settings.hud() && !hidden ? drawPanel(graphics, minecraft, nature, settings) : 0;
        if (alertTicks > 0) renderAlert(graphics, minecraft, delta, Math.max(34, bottom + 14));
    }

    /** @return the lower edge if the panel is at the top of the screen, otherwise 0 */
    private static int drawPanel(GuiGraphics graphics, Minecraft minecraft, ClientNature nature, ClientSettings settings) {
        Font font = minecraft.font;
        ClimateReading climate = nature.climate();
        WeatherSample sample = nature.sample();
        SeasonDate date = nature.snapshot().date();

        String temperature = temperature(climate.celsius(), settings);
        Component feels = Messages.text("hud.feels", temperature(climate.feelsLike(), settings));
        Component weather = Messages.weather(sample.type());
        String wind = String.format(Locale.ROOT, "%.0f", sample.windSpeed());
        Component windText = Messages.text("hud.wind", wind);
        Component day = Messages.text("hud.date", Component.translatable("season.dynamicnature." + date.season().id()), date.day(), date.daysInSeason());

        boolean showFeels = Math.abs(climate.celsius() - climate.feelsLike()) >= 1.5;
        int width = ICON + 4 + font.width(temperature) + (showFeels ? 6 + font.width(feels) : 0);
        if (climate.active()) width = Math.max(width, ICON + 4 + GAUGE_WIDTH);
        if (settings.hudWeather()) width = Math.max(width, ICON + 4 + font.width(weather) + 8 + ICON + 2 + font.width(windText));
        if (settings.hudSeason()) width = Math.max(width, ICON + 4 + font.width(day));
        int height = LINE + (climate.active() ? 6 : 0) + (settings.hudWeather() ? LINE : 0) + (settings.hudSeason() ? LINE : 0);

        int left = settings.hudCorner().right() ? graphics.guiWidth() - width - PADDING * 2 - settings.hudX() : settings.hudX();
        int top = settings.hudCorner().bottom() ? graphics.guiHeight() - height - PADDING * 2 - settings.hudY() : settings.hudY();
        int accent = temperatureColor(climate.celsius());
        graphics.fill(left, top, left + width + PADDING * 2, top + height + PADDING * 2 - 2, BACKGROUND);
        graphics.fill(left, top, left + 1, top + height + PADDING * 2 - 2, accent);

        int x = left + PADDING;
        int textX = x + ICON + 4;
        int y = top + PADDING;
        icon(graphics, "thermometer", x, y - 1, accent);
        graphics.drawString(font, temperature, textX, y, accent);
        if (showFeels) graphics.drawString(font, feels, textX + font.width(temperature) + 6, y, SOFT_TEXT);
        y += LINE;
        if (climate.active()) {
            renderGauge(graphics, climate.body(), textX, y - 2);
            y += 6;
        }
        if (settings.hudWeather()) {
            icon(graphics, "weather/" + sample.type().id(), x, y - 1, 0xFFFFFFFF);
            graphics.drawString(font, weather, textX, y, TEXT);
            int windX = textX + font.width(weather) + 8;
            arrow(graphics, minecraft, sample.windAngle(), windX, y - 1);
            graphics.drawString(font, windText, windX + ICON + 2, y, SOFT_TEXT);
            y += LINE;
        }
        if (settings.hudSeason()) {
            icon(graphics, "season/" + date.season().id(), x, y - 1, 0xFFFFFFFF);
            graphics.drawString(font, day, textX, y, SOFT_TEXT);
        }
        return settings.hudCorner().bottom() ? 0 : top + height + PADDING * 2;
    }

    private static String temperature(double celsius, ClientSettings settings) {
        return settings.fahrenheit()
                ? String.format(Locale.ROOT, "%.0f °F", Messages.fahrenheit(celsius))
                : String.format(Locale.ROOT, "%.0f °C", celsius == 0.0 ? 0.0 : celsius);
    }

    /** A bar from cold (left) to hot (right) with a mark for the own body. The middle is good. */
    private static void renderGauge(GuiGraphics graphics, double body, int x, int y) {
        for (int i = 0; i < GAUGE_WIDTH; i++) {
            double position = (i + 0.5) / GAUGE_WIDTH * 2.0 - 1.0;
            int color = position < 0.0
                    ? Colors.lerp(-position, 0xFF5E9E62, 0xFF4B8FE0)
                    : Colors.lerp(position, 0xFF5E9E62, 0xFFE0603A);
            graphics.fill(x + i, y + 1, x + i + 1, y + 3, color);
        }
        int mark = x + (int) Math.round((body + 1.0) * 0.5 * (GAUGE_WIDTH - 1));
        graphics.fill(mark - 1, y - 1, mark + 2, y + 5, 0xFF101418);
        graphics.fill(mark, y, mark + 1, y + 4, 0xFFFFFFFF);
    }

    /** The arrow shows where the wind blows to. Up means "away from the player", like on a compass that turns along. */
    private static void arrow(GuiGraphics graphics, Minecraft minecraft, double windAngle, int x, int y) {
        double looking = Math.toRadians(minecraft.player.getYRot()) + Math.PI / 2.0;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + ICON / 2.0F, y + ICON / 2.0F);
        // The picture points to the right, so a quarter turn is needed to make it point up.
        graphics.pose().rotate((float) (windAngle - looking - Math.PI / 2.0));
        graphics.pose().translate(-ICON / 2.0F, -ICON / 2.0F);
        icon(graphics, "wind", 0, 0, 0xFFFFFFFF);
        graphics.pose().popMatrix();
    }

    private static void icon(GuiGraphics graphics, String name, int x, int y, int color) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, DynamicNature.id("hud/" + name), x, y, ICON, ICON, color);
    }

    private static void renderAlert(GuiGraphics graphics, Minecraft minecraft, DeltaTracker delta, int y) {
        float left = alertTicks - delta.getGameTimeDeltaPartialTick(false);
        double fade = Maths.clamp01(left / 20.0) * Maths.clamp01((ALERT_TICKS - left) / 8.0);
        int alpha = (int) (fade * 255.0);
        if (alpha < 8) return;
        Component text = Messages.text("warning", Messages.weather(alertType));
        int width = minecraft.font.width(text);
        int center = graphics.guiWidth() / 2;
        graphics.fill(center - width / 2 - 10, y - 6, center + width / 2 + 10, y + 14, (int) (fade * 150.0) << 24 | 0x2A0E0A);
        graphics.fill(center - width / 2 - 10, y + 13, center + width / 2 + 10, y + 14, alpha << 24 | 0xE0603A);
        graphics.drawCenteredString(minecraft.font, text, center, y, alpha << 24 | 0xFFD9A0);
    }

    /** Frost or heat at the edge of the screen, the more the worse the player feels. */
    public static void renderBody(GuiGraphics graphics, DeltaTracker delta) {
        ClimateReading climate = ClientNature.get().climate();
        if (!climate.active()) return;
        double cold = Maths.smooth(-0.45, -1.0, climate.body());
        double hot = Maths.smooth(0.45, 1.0, climate.body());
        if (cold > 0.0) {
            overlay(graphics, FROST, Colors.argb(255.0 * cold, 255, 255, 255));
        } else if (hot > 0.0) {
            // A red glow from above and below. In the last stage it throbs like a headache.
            double pulse = climate.stage() == BodyTemperature.Stage.HEAT_STROKE
                    ? 0.85 + 0.15 * Math.sin(System.currentTimeMillis() / 220.0) : 1.0;
            int alpha = (int) (110.0 * hot * pulse);
            int color = alpha << 24 | 0xC8441E;
            int band = graphics.guiHeight() / 5;
            graphics.fillGradient(0, 0, graphics.guiWidth(), band, color, 0x00C8441E);
            graphics.fillGradient(0, graphics.guiHeight() - band, graphics.guiWidth(), graphics.guiHeight(), 0x00C8441E, color);
        }
    }

    private static void overlay(GuiGraphics graphics, Identifier texture, int color) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, width, height, width, height, color);
    }

    /** Blue for frost, white around ten degrees, orange and red for heat. */
    private static int temperatureColor(double celsius) {
        if (celsius < 0.0) return Colors.lerp(Maths.clamp01(-celsius / 25.0), 0xFFA9D4F5, 0xFF5AA0F0);
        if (celsius < 18.0) return Colors.lerp(celsius / 18.0, 0xFFA9D4F5, 0xFFE8EDE4);
        if (celsius < 30.0) return Colors.lerp((celsius - 18.0) / 12.0, 0xFFE8EDE4, 0xFFF5BE62);
        return Colors.lerp(Maths.clamp01((celsius - 30.0) / 14.0), 0xFFF5BE62, 0xFFF0593A);
    }
}
