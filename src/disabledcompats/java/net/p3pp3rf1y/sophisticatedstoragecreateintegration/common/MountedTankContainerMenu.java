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
import net.minecraft.world.item.ItemStack;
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
import net.p3pp3rf1y.sophisticatedstorage.block.TankItemStorageWrapper;
import net.p3pp3rf1y.sophisticatedstorage.block.TankStorageWrapper;
import net.p3pp3rf1y.sophisticatedstorage.common.gui.MovingTankContainerMenu;
import net.p3pp3rf1y.sophisticatedstorage.init.ModBlocks;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.init.ModContent;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedTankStorage;

import javax.annotation.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class MountedTankContainerMenu extends MovingTankContainerMenu {
	private final BlockPos localPos;

	public MountedTankContainerMenu(int id, Player player, AbstractContraptionEntity entity, BlockPos pos, MountedTankStorage opened,
			TankStorageWrapper wrapper) {
		super(ModContent.MOUNTED_TANK_CONTAINER_TYPE.get(), id, player, entity, () -> Optional.ofNullable(tankWrapper(storage(entity, pos))).orElse(wrapper),
				() -> Optional.ofNullable(storage(entity, pos)).orElse(opened).getStorageStack(),
				() -> tankWrapper(storage(entity, pos)) != null && player.distanceToSqr(entity.toGlobalVector(Vec3.atCenterOf(pos), 0)) < 64);
		localPos = pos;
	}

	private MountedTankContainerMenu(int id, Player player, BlockPos pos, TankItemStorageWrapper fallback) {
		super(ModContent.MOUNTED_TANK_CONTAINER_TYPE.get(), id, player, player, () -> fallback, fallback::getWrappedStorageStack, () -> false);
		localPos = pos;
	}

	public boolean isMissingTank() {
		return getEntity().filter(AbstractContraptionEntity.class::isInstance).isEmpty();
	}

	public Optional<LinkedStorageEndpointRole> getInstalledLinkedStorageEndpointRole() {
		return getEntity().filter(AbstractContraptionEntity.class::isInstance).map(AbstractContraptionEntity.class::cast)
				.map(entity -> storage(entity, localPos)).flatMap(tank -> StorageBlockEntity.getLinkedStorageEndpointRole(tank.getStorageStack()));
	}

	@Nullable
	private static MountedTankStorage storage(@Nullable AbstractContraptionEntity entity, BlockPos pos) {
		if (entity == null || !entity.isAlive() || entity.getContraption() == null) {
			return null;
		}
		MountedTankStorage tank = MountedTankStorage.getAt(entity.getContraption(), pos);
		return tank == null ? null : tank.owner();
	}

	@Nullable
	private static TankStorageWrapper tankWrapper(@Nullable MountedTankStorage tank) {
		return tank != null && !tank.getHolder().isPacked() && tank.getStorageWrapper() instanceof TankStorageWrapper wrapper ? wrapper : null;
	}

	public static MountedTankContainerMenu fromBuffer(int id, Inventory inventory, FriendlyByteBuf buffer) {
		int entityId = buffer.readInt();
		BlockPos pos = buffer.readBlockPos();
		AbstractContraptionEntity entity = inventory.player.level().getEntity(entityId) instanceof AbstractContraptionEntity contraption ? contraption : null;
		MountedTankStorage storage = storage(entity, pos);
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
			LinkedStorageEndpointData endpoint = storage == null ? null : storage.getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT);
			if (endpoint != null && endpoint.groupId().equals(groupId)) {
				ClientLinkedStorageContents.getContents(groupId).ifPresent(snapshot -> storage.getHolder()
						.bindClientLinkedStorage((IStorageWrapper) LinkedStorageHostFactories.get(factory).orElseThrow().create(snapshot, carrier)));
				ClientLinkedStorageContents.removeUpdatedGroup(groupId);
			}
		}
		TankStorageWrapper wrapper = tankWrapper(storage);
		if (entity != null && storage != null && wrapper != null) {
			return new MountedTankContainerMenu(id, inventory.player, entity, pos, storage, wrapper);
		}
		return new MountedTankContainerMenu(id, inventory.player, pos, new TankItemStorageWrapper(new ItemStack(ModBlocks.TANK_ITEM.get())));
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
