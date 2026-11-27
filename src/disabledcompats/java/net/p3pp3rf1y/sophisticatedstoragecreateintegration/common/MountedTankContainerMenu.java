package net.p3pp3rf1y.sophisticatedstoragecreateintegration.common;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.ClientLinkedStorageContents;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.ILinkedStorageVirtualHost;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointData;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointRole;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageGroupManager;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageGroupsSavedData;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageHostDescriptor;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageHostFactories;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.common.gui.MovingTankContainerMenu;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.init.ModContent;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedTankStorage;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class MountedTankContainerMenu extends MovingTankContainerMenu {
	private final BlockPos localPos;

	public MountedTankContainerMenu(int id, Player player, int entityId, BlockPos localPos) {
		this(id, player, (AbstractContraptionEntity) player.level().getEntity(entityId), localPos);
	}

	private MountedTankContainerMenu(int id, Player player, AbstractContraptionEntity entity, BlockPos pos) {
		super(ModContent.MOUNTED_TANK_CONTAINER_TYPE.get(), id, player, entity, () -> storage(entity, pos).getStorageWrapper(),
				() -> storage(entity, pos).getStorageStack(),
				() -> !storage(entity, pos).getHolder().isPacked() && player.distanceToSqr(entity.toGlobalVector(Vec3.atCenterOf(pos), 0)) < 64);
		localPos = pos;
	}

	public Optional<LinkedStorageEndpointRole> getInstalledLinkedStorageEndpointRole() {
		return getEntity().map(AbstractContraptionEntity.class::cast)
				.flatMap(entity -> StorageBlockEntity.getLinkedStorageEndpointRole(storage(entity, localPos).getStorageStack()));
	}

	private static MountedTankStorage storage(AbstractContraptionEntity entity, BlockPos pos) {
		return ((MountedTankStorage) entity.getContraption().getStorage().getAllItemStorages().get(pos)).owner();
	}

	public static MountedTankContainerMenu fromBuffer(int id, Inventory inventory, FriendlyByteBuf buffer) {
		int entityId = buffer.readInt();
		BlockPos pos = buffer.readBlockPos();
		if (buffer.readBoolean()) {
			UUID groupId = buffer.readUUID();
			long revision = buffer.readVarLong();
			Component name = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buffer);
			CompoundTag contents = Objects.requireNonNull(buffer.readNbt());
			int upgrades = buffer.readVarInt();
			ResourceLocation factory = buffer.readResourceLocation();
			CompoundTag carrier = Objects.requireNonNull(buffer.readNbt());
			ClientLinkedStorageContents.updateContents(groupId, revision, contents, name, 0, upgrades, 0);
			CompoundTag descriptor = new CompoundTag();
			descriptor.putString(LinkedStorageHostDescriptor.FACTORY_ID_TAG, factory.toString());
			descriptor.put(LinkedStorageHostDescriptor.VIRTUAL_CARRIER_TAG, carrier.copy());
			ClientLinkedStorageContents.updateHostDescriptor(groupId, descriptor);
			AbstractContraptionEntity entity = (AbstractContraptionEntity) inventory.player.level().getEntity(entityId);
			MountedTankStorage storage = storage(entity, pos);
			LinkedStorageEndpointData endpoint = storage.getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT);
			if (endpoint != null && endpoint.groupId().equals(groupId)) {
				ClientLinkedStorageContents.getContents(groupId).ifPresent(snapshot -> storage.getHolder()
						.bindClientLinkedStorage((IStorageWrapper) LinkedStorageHostFactories.get(factory).orElseThrow().create(snapshot, carrier)));
				ClientLinkedStorageContents.removeUpdatedGroup(groupId);
			}
		}
		return new MountedTankContainerMenu(id, inventory.player, entityId, pos);
	}

	public static void writeLinkedData(FriendlyByteBuf buffer, Player player, MountedTankStorage storage) {
		LinkedStorageEndpointData endpoint = storage.getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT);
		if (!(player.level() instanceof ServerLevel level) || endpoint == null) {
			buffer.writeBoolean(false);
			return;
		}
		LinkedStorageGroupManager manager = LinkedStorageGroupsSavedData.get(level).manager();
		if (!manager.isEndpointMember(endpoint.groupId(), endpoint.endpointId())) {
			buffer.writeBoolean(false);
			return;
		}
		IStorageWrapper host = storage.getStorageWrapper();
		buffer.writeBoolean(true);
		buffer.writeUUID(endpoint.groupId());
		buffer.writeVarLong(manager.getRevision(endpoint.groupId()));
		ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buffer,
				((ILinkedStorageVirtualHost) host).getLinkedStorageDisplayName().orElse(storage.getStorageStack().getHoverName()));
		FriendlyByteBuf.writeNbt(buffer, manager.resolveContents(endpoint.groupId()).orElseThrow().getContents());
		buffer.writeVarInt(host.getUpgradeHandler().getSlots());
		buffer.writeResourceLocation(manager.getHostDescriptor(endpoint.groupId()).orElseThrow().factoryId());
		FriendlyByteBuf.writeNbt(buffer, ((ILinkedStorageVirtualHost) host).getVirtualCarrierSnapshot().orElseThrow());
	}
}
