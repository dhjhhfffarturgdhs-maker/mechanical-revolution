package dev.mechanicalrevolution.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.kinetic.SequencerBlockEntity;
import dev.mechanicalrevolution.client.camera.CameraRemote;
import dev.mechanicalrevolution.client.camera.CameraStudio;
import dev.mechanicalrevolution.client.effect.EffectPlayer;
import dev.mechanicalrevolution.client.flight.FlightCamera;
import dev.mechanicalrevolution.client.flight.PilotInput;
import dev.mechanicalrevolution.client.gui.AdjustScreen;
import dev.mechanicalrevolution.client.gui.AircraftScreen;
import dev.mechanicalrevolution.client.gui.FilterScreen;
import dev.mechanicalrevolution.client.gui.ItemExplanations;
import dev.mechanicalrevolution.client.gui.MachineScreen;
import dev.mechanicalrevolution.client.gui.MonitorScreen;
import dev.mechanicalrevolution.client.gui.SequencerScreen;
import dev.mechanicalrevolution.client.gui.SettingsAccess;
import dev.mechanicalrevolution.client.gui.StockScreen;
import dev.mechanicalrevolution.client.gui.TimetableScreen;
import dev.mechanicalrevolution.client.guide.GuideScreen;
import dev.mechanicalrevolution.client.hud.BlueprintOutline;
import dev.mechanicalrevolution.client.hud.EngineerHud;
import dev.mechanicalrevolution.client.hud.FlightHud;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.client.motion.Landing;
import dev.mechanicalrevolution.client.render.BlockLayers;
import dev.mechanicalrevolution.client.render.BlockRenderers;
import dev.mechanicalrevolution.client.render.FluidRendering;
import dev.mechanicalrevolution.config.ClientConfig;
import dev.mechanicalrevolution.config.ConfigFile;
import dev.mechanicalrevolution.entity.VehicleEntity;
import dev.mechanicalrevolution.network.AircraftPayloads;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.WarehousePayloads;
import dev.mechanicalrevolution.registry.ModItems;
import dev.mechanicalrevolution.registry.ModMenus;

/** Entry point for everything a dedicated server does not need: graphics, texts and personal settings. */
public final class MechanicalRevolutionClient implements ClientModInitializer {
	private static final ConfigFile<ClientConfig> CONFIG = new ConfigFile<>(
			FabricLoader.getInstance().getConfigDir().resolve(MechanicalRevolution.MOD_ID + "-client.json"),
			new ClientConfig());

	static {
		// Read together with this class, because the language files may be needed before onInitializeClient runs.
		CONFIG.load();
	}

	@Override
	public void onInitializeClient() {
		BlockLayers.initialize();
		FluidRendering.initialize();
		ItemExplanations.initialize();
		SettingsAccess.initialize();
		ClientKinetics.initialize();
		BlockRenderers.initialize();
		EffectPlayer.initialize();
		EngineerHud.initialize();
		PilotInput.initialize();
		FlightHud.initialize();
		BlueprintOutline.initialize();
		CameraStudio.initialize();
		CameraRemote.initialize();
		Landing.initialize();
		GuideScreen.initialize();
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			FlightCamera.tick();
			FlightHud.tick();
		});
		ClientPlayNetworking.registerGlobalReceiver(AircraftPayloads.State.TYPE, (state, context) -> {
			if (context.client().level != null && context.client().level.getEntity(state.entity()) instanceof VehicleEntity aircraft) {
				aircraft.receive(state);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(AircraftPayloads.Report.TYPE,
				(report, context) -> context.client().setScreen(new AircraftScreen(report)));
		ClientPlayNetworking.registerGlobalReceiver(WarehousePayloads.Shelf.TYPE, (shelf, context) -> StockScreen.receive(context.client(), shelf));
		MenuScreens.register(ModMenus.MACHINE, MachineScreen::new);
		MenuScreens.register(ModMenus.FILTER, FilterScreen::new);
		ClientBridge.setSpeedSource(ClientKinetics::omega);
		ClientBridge.setWeldingCheck(MechanicalRevolutionClient::isWelding);
		ClientBridge.setHandlers(MechanicalRevolutionClient::openAdjustment, GuideScreen::open);
		ClientBridge.setMonitorHandler(MonitorScreen::open);
		ClientBridge.setLandingHandler(Landing::begin);
		ClientBridge.setTimetableHandler(hand -> Minecraft.getInstance().setScreen(new TimetableScreen(hand)));
	}

	private static boolean isWelding() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && player.isHolding(ModItems.WELDER);
	}

	private static void openAdjustment(BlockPos pos) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.level != null) {
			minecraft.setScreen(minecraft.level.getBlockEntity(pos) instanceof SequencerBlockEntity sequencer ? new SequencerScreen(sequencer)
					: AdjustScreen.create(minecraft.level, pos));
		}
	}

	public static ClientConfig config() {
		return CONFIG.content();
	}

	public static void saveConfig() {
		CONFIG.save();
	}
}
