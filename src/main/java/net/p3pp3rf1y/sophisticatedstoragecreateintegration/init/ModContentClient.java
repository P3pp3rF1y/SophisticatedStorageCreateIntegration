package net.p3pp3rf1y.sophisticatedstoragecreateintegration.init;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.SophisticatedStorageCreateIntegration;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.client.MountedLimitedBarrelScreen;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.client.MountedLimitedBarrelSettingsScreen;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.client.MountedStorageScreen;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.client.MountedStorageSettingsScreen;

public class ModContentClient {
	private static final DependentDeferredRegister.MenuScreen MENU_SCREENS = DependentDeferredRegister
			.createMenuScreens(SophisticatedStorageCreateIntegration.MOD_ID);

	public static void registerHandlers(IEventBus modBus) {
		MENU_SCREENS.registerScreen(ModContent.MOUNTED_STORAGE_CONTAINER_TYPE, MountedStorageScreen::constructScreen);
		MENU_SCREENS.registerScreen(ModContent.MOUNTED_STORAGE_SETTINGS_CONTAINER_TYPE, MountedStorageSettingsScreen::constructScreen);
		MENU_SCREENS.registerScreen(ModContent.MOUNTED_LIMITED_BARREL_CONTAINER_TYPE, MountedLimitedBarrelScreen::new);
		MENU_SCREENS.registerScreen(ModContent.MOUNTED_LIMITED_BARREL_SETTINGS_CONTAINER_TYPE, MountedLimitedBarrelSettingsScreen::new);
		MENU_SCREENS.register(modBus);
	}
}
