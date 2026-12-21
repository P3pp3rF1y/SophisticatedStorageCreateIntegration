package net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.common.MountedStorageSettingsContainerMenu;

public record OpenMountedStorageInventoryPayload(int contraptionEntityId, BlockPos localPos) implements CustomPacketPayload {
	public static final Type<OpenMountedStorageInventoryPayload> TYPE = new Type<>(SophisticatedCore.getIdentifier("open_mounted_storage_inventory"));
	public static final StreamCodec<ByteBuf, OpenMountedStorageInventoryPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.INT,
			OpenMountedStorageInventoryPayload::contraptionEntityId, BlockPos.STREAM_CODEC, OpenMountedStorageInventoryPayload::localPos,
			OpenMountedStorageInventoryPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public static void handlePayload(OpenMountedStorageInventoryPayload payload, IPayloadContext context) {
		if (!(context.player() instanceof ServerPlayer player) || !(player.containerMenu instanceof MountedStorageSettingsContainerMenu menu)
				|| menu.getContraptionEntityId() != payload.contraptionEntityId() || !menu.getLocalPos().equals(payload.localPos())
				|| !menu.stillValid(player)) {
			return;
		}

		menu.reopenInventory(player);
	}
}
