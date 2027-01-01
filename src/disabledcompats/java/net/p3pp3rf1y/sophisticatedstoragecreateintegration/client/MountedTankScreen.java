package net.p3pp3rf1y.sophisticatedstoragecreateintegration.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointRole;
import net.p3pp3rf1y.sophisticatedcore.util.NoopStorageWrapper;
import net.p3pp3rf1y.sophisticatedstorage.client.gui.TankScreen;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.common.MountedTankContainerMenu;

import java.util.Optional;

public class MountedTankScreen extends TankScreen<MountedTankContainerMenu> {
	public MountedTankScreen(MountedTankContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	protected void init() {
		if (getMenu().isMissingTank()) {
			onClose();
			return;
		}
		super.init();
	}

	@Override
	public Optional<LinkedStorageEndpointRole> getLinkedStorageEndpointRole() {
		if (getMenu().getStorageWrapper() == NoopStorageWrapper.INSTANCE) {
			return Optional.empty();
		}
		return getMenu().getInstalledLinkedStorageEndpointRole();
	}
}
