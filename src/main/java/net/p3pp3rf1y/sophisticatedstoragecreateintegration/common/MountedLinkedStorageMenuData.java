package net.p3pp3rf1y.sophisticatedstoragecreateintegration.common;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SortBy;
import net.p3pp3rf1y.sophisticatedcore.compat.create.ContraptionHelper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.inventory.ContainerContents;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.*;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageLinkedStorageHostWrapper;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedSophisticatedStorage;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class MountedLinkedStorageMenuData {
	private MountedLinkedStorageMenuData() {
	}

	private static void writeSnapshot(FriendlyByteBuf buffer, Player player, @Nullable LinkedStorageEndpointData endpoint) {
		if (!(player.level() instanceof ServerLevel level)) {
			buffer.writeBoolean(false);
			return;
		}
		if (endpoint == null) {
			buffer.writeBoolean(false);
			return;
		}
		LinkedStorageGroupManager manager = LinkedStorageGroupsSavedData.get(level).manager();
		Optional<StorageLinkedStorageHostWrapper> host = manager.resolveVirtualHost(endpoint.groupId())
				.filter(StorageLinkedStorageHostWrapper.class::isInstance).map(StorageLinkedStorageHostWrapper.class::cast);
		if (!manager.isEndpointMember(endpoint.groupId(), endpoint.endpointId()) || host.isEmpty()) {
			buffer.writeBoolean(false);
			return;
		}
		buffer.writeBoolean(true);
		buffer.writeUUID(endpoint.groupId());
		buffer.writeVarLong(manager.getRevision(endpoint.groupId()));
		ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buffer, host.get().getDisplayName());
		buffer.writeNbt((CompoundTag) ContainerContents.CODEC.encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE),
				manager.resolveContents(endpoint.groupId()).orElseThrow().getContents(endpoint.groupId())).getOrThrow());
		buffer.writeVarInt(host.get().getInventoryHandler().size());
		buffer.writeVarInt(host.get().getUpgradeHandler().size());
		buffer.writeVarInt(host.get().getColumnsTaken());
		buffer.writeEnum(host.get().getSortBy());
		buffer.writeNbt(host.get().getVirtualCarrierSnapshot().orElseThrow());
	}

	public static Position read(FriendlyByteBuf buffer, Player player) {
		int entityId = buffer.readInt();
		BlockPos localPos = buffer.readBlockPos();
		if (!buffer.readBoolean()) {
			return new Position(entityId, localPos);
		}
		UUID groupId = buffer.readUUID();
		long revision = buffer.readVarLong();
		Component name = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buffer);
		CompoundTag contentsTag = buffer.readNbt();
		if (contentsTag == null) {
			return new Position(entityId, localPos);
		}
		ContainerContents contents = ContainerContents.CODEC.parse(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), contentsTag)
				.getOrThrow();
		int inventorySlots = buffer.readVarInt();
		int upgradeSlots = buffer.readVarInt();
		int columnsTaken = buffer.readVarInt();
		SortBy sortBy = buffer.readEnum(SortBy.class);
		CompoundTag carrier = buffer.readNbt();
		if (carrier == null) {
			return new Position(entityId, localPos);
		}
		ClientLinkedStorageContents.updateContents(groupId, revision, contents, name, inventorySlots, upgradeSlots, columnsTaken, sortBy);
		CompoundTag profiledCarrier = StorageLinkedStorageHostWrapper.applyClientSnapshotProfile(carrier, name, inventorySlots, upgradeSlots);
		if (player.level().getEntity(entityId) instanceof AbstractContraptionEntity entity
				&& ContraptionHelper.getMountedStorage(entity, localPos) instanceof MountedSophisticatedStorage storage
				&& storage.getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT) instanceof LinkedStorageEndpointData endpoint
				&& groupId.equals(endpoint.groupId())) {
			ClientLinkedStorageContents.getContents(groupId).ifPresent(
					snapshot -> storage.getStorageHolder().bindClientLinkedStorage(StorageLinkedStorageHostWrapper.create(snapshot, profiledCarrier)));
			ClientLinkedStorageContents.removeUpdatedGroup(groupId);
		}
		return new Position(entityId, localPos);
	}

	public record Position(int entityId, BlockPos localPos) {
	}

	public record Target(AbstractContraptionEntity entity, BlockPos localPos, MountedSophisticatedStorage storage, IStorageWrapper wrapper, Item item,
			@Nullable LinkedStorageEndpointData endpoint) {
		public Target(AbstractContraptionEntity entity, BlockPos localPos, MountedSophisticatedStorage storage, IStorageWrapper wrapper) {
			this(entity, localPos, storage, wrapper, storage.getStorageStack().getItem(),
					storage.getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT));
		}

		@Nullable
		public static Target find(Player player, int entityId, BlockPos localPos) {
			if (player.level().getEntity(entityId) instanceof AbstractContraptionEntity entity
					&& ContraptionHelper.getMountedStorage(entity, localPos) instanceof MountedSophisticatedStorage storage) {
				return new Target(entity, localPos, storage, storage.getStorageWrapper());
			}
			return null;
		}

		public boolean stillValid(Player player) {
			return player.level().getEntity(entity.getId()) == entity && entity.isAlive() && player.isWithinEntityInteractionRange(entity, 4.0F)
					&& ContraptionHelper.getMountedStorage(entity, localPos) == storage && storage.getStorageStack().getItem() == item
					&& Objects.equals(endpoint, storage.getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT))
					&& storage.getStorageWrapper() == wrapper
					&& (endpoint == null || player.level().isClientSide() || player.level() instanceof ServerLevel level
							&& LinkedStorageGroupsSavedData.get(level).manager().isEndpointMember(endpoint.groupId(), endpoint.endpointId()));
		}

		public void write(FriendlyByteBuf buffer, Player player) {
			buffer.writeInt(entity.getId());
			buffer.writeBlockPos(localPos);
			writeSnapshot(buffer, player, endpoint);
		}
	}
}
