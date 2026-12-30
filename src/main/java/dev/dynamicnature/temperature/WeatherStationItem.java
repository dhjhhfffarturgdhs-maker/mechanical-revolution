package dev.dynamicnature.temperature;

import dev.dynamicnature.localization.Messages;
import dev.dynamicnature.simulation.ServerNature;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** A pocket weather station. A right click shows temperature, humidity, wind and pressure, and makes a forecast. */
public final class WeatherStationItem extends Item {
    private static final int COOLDOWN_TICKS = 10;

    public WeatherStationItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            ServerNature nature = ServerNature.get(serverPlayer.level());
            if (nature == null) {
                serverPlayer.displayClientMessage(Messages.inactiveHere(), true);
            } else {
                Messages.weatherStation(serverPlayer, nature).forEach(serverPlayer::sendSystemMessage);
            }
            player.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN_TICKS);
        }
        return InteractionResult.SUCCESS;
    }
}
