package net.p3pp3rf1y.sophisticatedstoragecreateintegration.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlock;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedStorageReadContext;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedTankContraption;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedTankLifecycle;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedTankStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(Contraption.class)
public class MixinContraption implements MountedTankContraption {
	@Shadow(remap = false)
	protected MountedStorageManager storage;

	@Unique
	private Map<BlockPos, ItemStack> sophisticatedStorage$capturedTanks = Map.of();

	@WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
	private void preserveDroppedTank(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity blockEntity, Operation<Void> original, Level world,
			StructureTransform transform) {
		if (state.getBlock() instanceof TankBlock) {
			Contraption contraption = (Contraption) (Object) this;
			for (Map.Entry<BlockPos, MountedItemStorage> entry : contraption.getStorage().getAllItemStorages().entrySet()) {
				BlockPos target = transform.apply(entry.getKey());
				if (target.getY() == level.getMinBuildHeight()) {
					target = target.above();
				}
				if (target.equals(pos) && entry.getValue() instanceof MountedTankStorage tank) {
					tank.recordDrop(pos);
					return;
				}
			}
		}
		original.call(state, level, pos, blockEntity);
	}

	@Inject(method = "removeBlocksFromWorld", at = @At("HEAD"))
	private void partitionTanksBeforeAssembly(Level level, BlockPos offset, CallbackInfo ci) {
		Contraption contraption = (Contraption) (Object) this;
		sophisticatedStorage$capturedTanks = MountedTankLifecycle.capture(contraption, level, contraption.anchor.offset(offset));
	}

	@Inject(method = "addBlocksToWorld", at = @At("RETURN"))
	private void restoreTankColumns(Level level, StructureTransform transform, CallbackInfo ci) {
		MountedTankLifecycle.disassemble((Contraption) (Object) this, level);
	}

	@Inject(method = "onEntityCreated", at = @At("RETURN"))
	private void bindTankCapabilities(AbstractContraptionEntity entity, CallbackInfo ci) {
		Contraption contraption = (Contraption) (Object) this;
		if (!(contraption instanceof CarriageContraption)) {
			sophisticatedStorage$initializeMountedTanks();
		}
	}

	@Override
	public void sophisticatedStorage$initializeMountedTanks() {
		Contraption contraption = (Contraption) (Object) this;
		MountedTankLifecycle.applyCaptured(contraption, sophisticatedStorage$capturedTanks);
		sophisticatedStorage$capturedTanks = Map.of();
		MountedTankLifecycle.bind(contraption);
	}

	@Override
	public MountedStorageManager sophisticatedStorage$getBackingStorage() {
		return storage;
	}

	@Inject(method = "readNBT", at = @At("RETURN"))
	private void bindLoadedTankCapabilities(Level level, CompoundTag nbt, boolean spawnData, CallbackInfo ci) {
		MountedTankLifecycle.bind((Contraption) (Object) this);
	}

	@Inject(method = "readNBT", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/MountedStorageManager;read(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;ZLcom/simibubi/create/content/contraptions/Contraption;)V"))
	private void setMountedStorageReadLevel(Level level, CompoundTag nbt, boolean spawnData, CallbackInfo ci) {
		if (level instanceof ServerLevel serverLevel) {
			MountedStorageReadContext.setServerLevel(serverLevel);
		}
	}

	@Inject(method = "readNBT", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/MountedStorageManager;read(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;ZLcom/simibubi/create/content/contraptions/Contraption;)V", shift = At.Shift.AFTER))
	private void clearMountedStorageReadLevel(Level level, CompoundTag nbt, boolean spawnData, CallbackInfo ci) {
		if (level instanceof ServerLevel) {
			MountedStorageReadContext.clearServerLevel();
		}
	}
}
