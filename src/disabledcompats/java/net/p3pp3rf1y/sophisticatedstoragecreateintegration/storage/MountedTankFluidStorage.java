package net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.contraption.storage.fluid.MountedFluidStorage;
import com.simibubi.create.api.contraption.storage.fluid.MountedFluidStorageType;
import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.init.ModContent;

import javax.annotation.Nullable;

public class MountedTankFluidStorage extends MountedFluidStorage {
	public static final MapCodec<MountedTankFluidStorage> CODEC = BlockPos.CODEC.fieldOf("position").xmap(MountedTankFluidStorage::new,
			storage -> storage.localPos);
	private BlockPos localPos;
	@Nullable
	private Contraption contraption;

	public MountedTankFluidStorage(BlockPos localPos) {
		super(ModContent.MOUNTED_TANK_FLUID_STORAGE_TYPE.get());
		this.localPos = localPos;
	}

	public void bind(Contraption contraption, BlockPos localPos) {
		this.contraption = contraption;
		this.localPos = localPos;
	}

	@Nullable
	private IFluidHandler handler() {
		if (contraption != null && contraption.getStorage().getAllItemStorages().get(localPos) instanceof MountedTankStorage tank
				&& tank.getOwnerPos().equals(localPos)) {
			return tank.getExternalFluidHandler();
		}
		return null;
	}

	@Override
	public int getTanks() {
		// Create caches the combined handler's indices before captured column owners are assigned.
		// Non-owning segments retain an empty, zero-capacity index.
		return 1;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		IFluidHandler handler = handler();
		return handler == null ? FluidStack.EMPTY : handler.getFluidInTank(tank);
	}

	@Override
	public int getTankCapacity(int tank) {
		IFluidHandler handler = handler();
		return handler == null ? 0 : handler.getTankCapacity(tank);
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		IFluidHandler handler = handler();
		return handler != null && handler.isFluidValid(tank, stack);
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		IFluidHandler handler = handler();
		return handler == null ? 0 : handler.fill(resource, action);
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		IFluidHandler handler = handler();
		return handler == null ? FluidStack.EMPTY : handler.drain(resource, action);
	}

	@Override
	public FluidStack drain(int amount, FluidAction action) {
		IFluidHandler handler = handler();
		return handler == null ? FluidStack.EMPTY : handler.drain(amount, action);
	}

	@Override
	public void unmount(Level level, BlockState state, BlockPos pos, @Nullable BlockEntity blockEntity) {
		// The item-side lifecycle restores the column once all blocks have been placed.
	}

	public static class Type extends MountedFluidStorageType<MountedTankFluidStorage> {
		public Type() {
			super(MountedTankFluidStorage.CODEC);
		}

		@Override
		@Nullable
		public MountedTankFluidStorage mount(Level level, BlockState state, BlockPos pos, @Nullable BlockEntity blockEntity) {
			return blockEntity == null ? null : new MountedTankFluidStorage(BlockPos.ZERO);
		}
	}
}
