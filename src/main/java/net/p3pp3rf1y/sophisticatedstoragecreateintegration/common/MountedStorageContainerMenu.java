package net.p3pp3rf1y.sophisticatedstoragecreateintegration.common;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedcore.common.gui.ISyncedContainer;
import net.p3pp3rf1y.sophisticatedcore.compat.create.MountedStorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.compat.create.MountedStorageSettingsContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.compat.create.MountedStorageSettingsPayload;
import net.p3pp3rf1y.sophisticatedcore.inventory.ContainerContents;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.*;
import net.p3pp3rf1y.sophisticatedcore.settings.itemdisplay.ItemDisplaySettingsCategory;
import net.p3pp3rf1y.sophisticatedcore.util.NoopStorageWrapper;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.client.gui.StorageTranslationHelper;
import net.p3pp3rf1y.sophisticatedstorage.entity.MovingStorageWrapper;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.init.ModContent;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedSophisticatedStorage;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class MountedStorageContainerMenu extends MountedStorageContainerMenuBase implements ISyncedContainer {
	@Override
	public Optional<UUID> getLinkedStorageGroupId() {
		return Optional.ofNullable(openedEndpoint).map(LinkedStorageEndpointData::groupId);
	}

	@Nullable
	private final MountedLinkedStorageMenuData.Target openedTarget;
	@Nullable
	private final LinkedStorageEndpointData openedEndpoint;
	private ContainerContents.SettingsData lastLinkedSettingsData;

	public Optional<LinkedStorageEndpointRole> getInstalledLinkedStorageEndpointRole() {
		return getMountedStorage().flatMap(storage -> StorageBlockEntity.getLinkedStorageEndpointRole(storage.getStorageStack()));
	}

	public MountedStorageContainerMenu(int containerId, Player player, int contraptionEntityId, BlockPos localPos) {
		this(ModContent.MOUNTED_STORAGE_CONTAINER_TYPE.get(), containerId, player, contraptionEntityId, localPos);
	}

	public MountedStorageContainerMenu(MenuType<?> menuType, int containerId, Player player, int contraptionEntityId, BlockPos localPos) {
		this(menuType, containerId, player, contraptionEntityId, localPos, MountedLinkedStorageMenuData.Target.find(player, contraptionEntityId, localPos));
	}

	public MountedStorageContainerMenu(int containerId, Player player, MountedLinkedStorageMenuData.Target target) {
		this(ModContent.MOUNTED_STORAGE_CONTAINER_TYPE.get(), containerId, player, target);
	}

	protected MountedStorageContainerMenu(MenuType<?> menuType, int containerId, Player player, MountedLinkedStorageMenuData.Target target) {
		this(menuType, containerId, player, target.entity().getId(), target.localPos(), target);
	}

	private MountedStorageContainerMenu(MenuType<?> menuType, int containerId, Player player, int contraptionEntityId, BlockPos localPos,
			@Nullable MountedLinkedStorageMenuData.Target target) {
		super(menuType, containerId, player, target == null ? NoopStorageWrapper.INSTANCE : target.wrapper(), NoopStorageWrapper.INSTANCE, -1, false,
				contraptionEntityId, localPos);
		openedTarget = target;
		openedEndpoint = target == null ? null : target.endpoint();
		if (target != null) {
			target.storage().getStorageHolder().startOpen(player, target.entity());
		}
	}

	public static MountedStorageContainerMenu fromBuffer(int windowId, Inventory playerInventory, FriendlyByteBuf buffer) {
		MountedLinkedStorageMenuData.Position position = MountedLinkedStorageMenuData.read(buffer, playerInventory.player);
		return new MountedStorageContainerMenu(windowId, playerInventory.player, position.entityId(), position.localPos());
	}

	@Override
	public boolean stillValid(Player player) {
		return openedTarget != null && openedTarget.stillValid(player);
	}

	@Override
	public boolean detectSettingsChangeAndReload() {
		if (openedEndpoint != null && player.level().isClientSide()) {
			boolean snapshotChanged = ClientLinkedStorageContents.removeUpdatedGroup(openedEndpoint.groupId());
			boolean settingsChanged = ClientLinkedStorageContents.removeUpdatedSettings(openedEndpoint.groupId());
			return (snapshotChanged || settingsChanged) && ClientLinkedStorageContents.getContents(openedEndpoint.groupId()).map(contents -> {
				if (snapshotChanged && mountedStorage instanceof MountedSophisticatedStorage storage) {
					storage.getStorageHolder().refreshClientLinkedStorage();
				}
				storageWrapper.getSettingsHandler().reloadFrom(contents.getContents(openedEndpoint.groupId()).settings());
				if (snapshotChanged) {
					refreshUpgradeControls();
				}
				return true;
			}).orElse(false);
		}
		return super.detectSettingsChangeAndReload();
	}

	@Override
	protected void sendStorageSettingsToClient() {
		if (openedEndpoint != null) {
			ContainerContents.SettingsData settingsData = storageWrapper.getSettingsHandler().getSettingsData();
			if (lastLinkedSettingsData == null || !lastLinkedSettingsData.equals(settingsData)) {
				lastLinkedSettingsData = settingsData.copy();
				if (player instanceof ServerPlayer serverPlayer && stillValid(player)) {
					PacketDistributor.sendToPlayer(serverPlayer, new LinkedStorageSettingsPayload(openedEndpoint.groupId(), lastLinkedSettingsData));
				}
			}
			return;
		}
		super.sendStorageSettingsToClient();
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		getContraptionEntity().ifPresent(contraptionEntity -> {
			if (mountedStorage instanceof MountedSophisticatedStorage mountedSophisticatedStorage) {
				mountedSophisticatedStorage.getStorageHolder().stopOpen(player, contraptionEntity);
			}
		});
	}

	@Override
	protected void onUpgradeChanged() {
		if (player.level().isClientSide()) {
			return;
		}
		storageWrapper.getSettingsHandler().getTypeCategory(ItemDisplaySettingsCategory.class).itemsChanged();
	}

	@Override
	@Nullable
	protected final MountedStorageSettingsContainerMenuBase instantiateSettingsContainerMenu(int windowId, Player player, int contraptionEntityId,
			BlockPos localPos) {
		// The provider factory runs after ServerPlayer closes the inventory menu.
		if (openedTarget != null && openedTarget.stillValid(player)) {
			MountedStorageSettingsContainerMenu menu = createSettingsMenu(windowId, player, openedTarget);
			if (menu.stillValid(player)) {
				return menu;
			}
		}
		if (player instanceof ServerPlayer serverPlayer && serverPlayer.containerMenu == serverPlayer.inventoryMenu) {
			// This menu's ID survives the silent server-side close.
			serverPlayer.connection.send(new ClientboundContainerClosePacket(containerId));
		}
		return null;
	}

	protected MountedStorageSettingsContainerMenu createSettingsMenu(int windowId, Player player, MountedLinkedStorageMenuData.Target target) {
		return new MountedStorageSettingsContainerMenu(windowId, player, target);
	}

	@Override
	protected void writeSettingsContainerMenuExtraData(FriendlyByteBuf buffer) {
		if (openedTarget != null) {
			openedTarget.write(buffer, player);
		}
	}

	@Override
	protected CompoundTag getSettingsTag(CompoundTag contents) {
		return contents.getCompoundOrEmpty(MovingStorageWrapper.SETTINGS);
	}

	public float getSlotFillPercentage(int slot) {
		List<Float> slotFillRatios = getMountedStorage().map(m -> m.getStorageWrapper().getRenderDataHandler().getDisplayData().slotFillRatios())
				.orElse(Collections.emptyList());
		return slot > -1 && slot < slotFillRatios.size() ? slotFillRatios.get(slot) : 0;
	}

	@Override
	protected String getSettingsTitleKey() {
		return StorageTranslationHelper.INSTANCE.translGui("settings.title");
	}

	@Override
	protected CustomPacketPayload instantiateSettingsPayload(UUID uuid, ContainerContents.SettingsData settingsData) {
		return new MountedStorageSettingsPayload(uuid, settingsData);
	}
}
