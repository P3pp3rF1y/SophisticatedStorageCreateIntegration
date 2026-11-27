package net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage;

import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlockEntity;

import javax.annotation.Nullable;

public class MountedTankStorageType extends MountedItemStorageType<MountedTankStorage> {
	public MountedTankStorageType() {
		super(MountedTankStorage.CODEC);
	}

	@Override
	@Nullable
	public MountedTankStorage mount(Level level, BlockState state, BlockPos pos, @Nullable BlockEntity blockEntity) {
		return blockEntity instanceof TankBlockEntity ? new MountedTankStorage(new ItemStack(state.getBlock()), BlockPos.ZERO) : null;
	}
}
