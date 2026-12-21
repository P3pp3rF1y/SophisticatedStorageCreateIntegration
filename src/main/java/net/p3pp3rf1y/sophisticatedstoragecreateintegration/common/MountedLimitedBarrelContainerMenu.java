package net.p3pp3rf1y.sophisticatedstoragecreateintegration.common;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.init.ModContent;

import java.util.List;

public class MountedLimitedBarrelContainerMenu extends MountedStorageContainerMenu {
	public MountedLimitedBarrelContainerMenu(int containerId, Player player, int contraptionEntityId, BlockPos localPos) {
		super(ModContent.MOUNTED_LIMITED_BARREL_CONTAINER_TYPE.get(), containerId, player, contraptionEntityId, localPos);
	}

	public MountedLimitedBarrelContainerMenu(int containerId, Player player, MountedLinkedStorageMenuData.Target target) {
		super(ModContent.MOUNTED_LIMITED_BARREL_CONTAINER_TYPE.get(), containerId, player, target);
	}

	public static MountedLimitedBarrelContainerMenu fromBuffer(int windowId, Inventory playerInventory, FriendlyByteBuf buffer) {
		MountedLinkedStorageMenuData.Position position = MountedLinkedStorageMenuData.read(buffer, playerInventory.player);
		return new MountedLimitedBarrelContainerMenu(windowId, playerInventory.player, position.entityId(), position.localPos());
	}

	@Override
	protected MountedStorageSettingsContainerMenu createSettingsMenu(int windowId, Player player, MountedLinkedStorageMenuData.Target target) {
		return new MountedLimitedBarrelSettingsContainerMenu(windowId, player, target);
	}

	@Override
	public List<Integer> getSlotOverlayColors(int slot) {
		return List.of();
	}
}
