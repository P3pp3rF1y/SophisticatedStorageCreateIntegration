package net.p3pp3rf1y.sophisticatedstoragecreateintegration.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage.MountedTankContraption;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CarriageContraption.class)
public class MixinCarriageContraption {
	@Shadow(remap = false)
	@Final
	static MountedStorageManager fallbackStorage;

	@Unique
	private boolean sophisticatedStorage$clientStorageReady;

	@Inject(method = "swapStorageAfterAssembly(Lcom/simibubi/create/content/trains/entity/CarriageContraptionEntity;)V", at = @At("RETURN"), remap = false)
	private void bindTankCapabilities(CarriageContraptionEntity entity, CallbackInfo ci) {
		((MountedTankContraption) this).sophisticatedStorage$initializeMountedTanks();
	}

	@Inject(method = "readNBT(Lnet/minecraft/world/level/Level;Lnet/minecraft/nbt/CompoundTag;Z)V", at = @At("RETURN"), remap = false)
	private void markClientStorageReady(Level level, CompoundTag nbt, boolean spawnData, CallbackInfo ci) {
		sophisticatedStorage$clientStorageReady = spawnData && level.isClientSide();
	}

	@ModifyReturnValue(method = "getStorage()Lcom/simibubi/create/content/contraptions/MountedStorageManager;", at = @At("RETURN"), remap = false)
	private MountedStorageManager useClientCarriageStorage(MountedStorageManager original) {
		if (sophisticatedStorage$clientStorageReady && original == fallbackStorage) {
			return ((MountedTankContraption) this).sophisticatedStorage$getBackingStorage();
		}
		return original;
	}
}
