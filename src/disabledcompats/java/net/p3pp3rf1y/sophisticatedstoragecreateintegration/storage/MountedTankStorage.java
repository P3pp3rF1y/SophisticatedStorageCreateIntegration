package net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SophisticatedMenuProvider;
import net.p3pp3rf1y.sophisticatedcore.compat.create.MountedStorageBase;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.EnderLinkerItem;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.ILinkedStorageBlockEndpoint;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.ILinkedStorageEndpointAdapter;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointData;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageGroupsSavedData;
import net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageService;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeItemBase;
import net.p3pp3rf1y.sophisticatedcore.util.NoopStorageWrapper;
import net.p3pp3rf1y.sophisticatedstorage.block.MovingTankContents;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockBase;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlock;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.block.TankStorageWrapper;
import net.p3pp3rf1y.sophisticatedstorage.entity.MovingTankLinkedStorageEndpointAdapter;
import net.p3pp3rf1y.sophisticatedstorage.entity.StorageHolderTierUpgradeHandler;
import net.p3pp3rf1y.sophisticatedstorage.entity.StorageHolderToolHandler;
import net.p3pp3rf1y.sophisticatedstorage.init.ModDataComponents;
import net.p3pp3rf1y.sophisticatedstorage.item.StorageTierUpgradeItem;
import net.p3pp3rf1y.sophisticatedstorage.item.StorageToolItem;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.common.MountedTankContainerMenu;
import net.p3pp3rf1y.sophisticatedstoragecreateintegration.init.ModContent;

import javax.annotation.Nullable;

public class MountedTankStorage extends MountedStorageBase {
	public static final MapCodec<MountedTankStorage> CODEC = RecordCodecBuilder
			.mapCodec(instance -> instance.group(ItemStack.OPTIONAL_CODEC.fieldOf("stack").forGetter(MountedTankStorage::getStorageStack),
					BlockPos.CODEC.fieldOf("owner").forGetter(storage -> storage.ownerPos)).apply(instance, MountedTankStorage::new));
	private static final ILinkedStorageEndpointAdapter<ILinkedStorageBlockEndpoint> LINK_ADAPTER = new MovingTankLinkedStorageEndpointAdapter(
			endpoint -> ((MountedStorageHolder) endpoint).getInstalledStorageItem(),
			(endpoint, stack) -> ((MountedStorageHolder) endpoint).setStorageItem(stack));
	private BlockPos ownerPos;
	private BlockPos localPos = BlockPos.ZERO;
	@Nullable
	private Contraption contraption;
	@Nullable
	private BlockPos placedPos;
	@Nullable
	private BlockPos droppedPos;
	private boolean dirty = true;
	private ItemStack renderedStack = ItemStack.EMPTY;
	@Nullable
	private TankBlockEntity renderedTank;
	private final MountedStorageHolder holder;

	public MountedTankStorage(ItemStack stack, BlockPos ownerPos) {
		super(ModContent.MOUNTED_TANK_STORAGE_TYPE.get(), stack);
		this.ownerPos = ownerPos;
		holder = new MountedStorageHolder(this::getStorageStack, this::setStorageStack) {
			@Override
			public boolean isLinkedStorageLinkCandidate() {
				return !isPacked() && !getInstalledStorageItem().isEmpty();
			}
			@Override
			public ILinkedStorageEndpointAdapter<ILinkedStorageBlockEndpoint> getLinkedStorageBlockEndpointAdapter() {
				return LINK_ADAPTER;
			}
			@Override
			public void sendStorageUpdatePayload() {
				// SyncedMountedStorage serializes the sole authoritative snapshot.
			}
		};
		MountedStorageReadContext.getServerLevel().ifPresent(holder::setLevel);
	}

	public BlockPos getOwnerPos() {
		return ownerPos;
	}

	public MountedStorageHolder getHolder() {
		return holder;
	}

	@Nullable
	public IFluidHandler getExternalFluidHandler() {
		IStorageFluidHandler handler = owner().holder.getTankFluidAccess(false);
		return handler == null ? null : new LegacyMountedFluidAccess(handler);
	}

	private record LegacyMountedFluidAccess(IStorageFluidHandler handler) implements IFluidHandler {
		@Override
		public int getTanks() {
			return handler.size();
		}

		@Override
		public FluidStack getFluidInTank(int tank) {
			return handler.getResource(tank).toStack(handler.getAmountAsInt(tank));
		}

		@Override
		public int getTankCapacity(int tank) {
			return (int) handler.getCapacityAsLong(tank, handler.getResource(tank));
		}

		@Override
		public boolean isFluidValid(int tank, FluidStack fluid) {
			return handler.isValid(tank, FluidResource.of(fluid));
		}

		@Override
		public int fill(FluidStack fluid, FluidAction action) {
			try (Transaction transaction = Transaction.openRoot()) {
				int inserted = handler.insert(0, FluidResource.of(fluid), fluid.getAmount(), transaction);
				if (action.execute()) {
					transaction.commit();
				}
				return inserted;
			}
		}

		@Override
		public FluidStack drain(FluidStack fluid, FluidAction action) {
			return drain(FluidResource.of(fluid), fluid.getAmount(), action);
		}

		@Override
		public FluidStack drain(int amount, FluidAction action) {
			return drain(handler.getResource(0), amount, action);
		}

		private FluidStack drain(FluidResource resource, int amount, FluidAction action) {
			try (Transaction transaction = Transaction.openRoot()) {
				int extracted = handler.extract(0, resource, amount, transaction);
				if (action.execute()) {
					transaction.commit();
				}
				return resource.toStack(extracted);
			}
		}
	}

	public void assign(BlockPos owner, ItemStack stack) {
		ownerPos = owner;
		holder.setStorageItem(stack);
	}

	public void bind(Contraption contraption, BlockPos localPos) {
		boolean initialize = this.contraption != contraption || holder.getEntity() != contraption.entity;
		this.contraption = contraption;
		this.localPos = localPos;
		if (initialize && contraption.entity != null) {
			holder.initEntityLevelAndPositions(contraption.entity, localPos, contraption.entity.level(),
					contraption.entity.toGlobalVector(Vec3.atLowerCornerOf(localPos), 0), contraption.getBlocks().get(localPos).state());
		}
	}

	public MountedTankStorage owner() {
		MountedTankStorage owner = contraption == null ? null : getAt(contraption, ownerPos);
		return owner == null ? this : owner;
	}

	@Nullable
	public static MountedTankStorage getAt(Contraption contraption, BlockPos pos) {
		return contraption.getStorage().getAllItemStorages().get(pos) instanceof MountedTankStorage tank ? tank : null;
	}

	@Override
	public void setStorageStack(ItemStack stack) {
		super.setStorageStack(stack);
		dirty = true;
	}

	@Override
	protected IItemHandlerModifiable getExternalItemHandler() {
		return NoopStorageWrapper.INSTANCE.getInventoryForInputOutput();
	}

	@Override
	public IStorageWrapper getStorageWrapper() {
		return ownerPos.equals(localPos) ? holder.getStorageWrapper() : owner() == this ? NoopStorageWrapper.INSTANCE : owner().getStorageWrapper();
	}

	@Override
	public void updateWithSyncedStorageStack(ItemStack stack, boolean refreshBlockRender) {
		holder.setStorageItem(stack);
		refreshRender();
	}

	@Override
	public void afterSync(Contraption contraption, BlockPos localPos) {
		bind(contraption, localPos);
		refreshRender();
	}

	private void refreshRender() {
		if (contraption != null && contraption.getBlockEntityClientSide(localPos) instanceof TankBlockEntity tank) {
			MountedTankStorage owner = owner();
			if (!owner.getStorageStack().isEmpty() && (renderedTank != tank || !ItemStack.isSameItemSameComponents(renderedStack, owner.getStorageStack()))) {
				tank.restoreMovingRenderStack(owner.getStorageStack(), owner == this ? null : ownerPos);
				renderedStack = owner.getStorageStack().copy();
				renderedTank = tank;
			}
		}
	}

	public void tick(MovementContext context) {
		bind(context.contraption, context.localPos);
		if (ownerPos.equals(localPos)) {
			holder.setPosition(context.position);
			holder.tick(context.contraption.entity);
		}
		if (context.world.isClientSide()) {
			refreshRender();
		}
	}

	@Override
	public boolean isDirty() {
		return dirty && contraption != null && contraption.entity != null && !contraption.entity.level().isClientSide;
	}

	@Override
	public void markClean() {
		dirty = false;
	}

	@Override
	public void unmount(Level level, BlockState state, BlockPos pos, @Nullable BlockEntity blockEntity) {
		if (blockEntity instanceof TankBlockEntity) {
			placedPos = pos.immutable();
		}
	}

	@Nullable
	BlockPos takePlacedPos() {
		BlockPos pos = placedPos;
		placedPos = null;
		return pos;
	}

	public void recordDrop(BlockPos pos) {
		droppedPos = pos.immutable();
	}

	@Nullable
	BlockPos takeDroppedPos() {
		BlockPos pos = droppedPos;
		droppedPos = null;
		return pos;
	}

	public ItemStack snapshot(ServerLevel level) {
		ItemStack snapshot = getStorageStack().copy();
		if (holder.isPrimaryLinkedStorage()) {
			return MovingTankContents.snapshotContents(snapshot, holder.getStorageWrapper(), level.registryAccess());
		}
		return snapshot;
	}

	@Override
	public void onContraptionDestroyed() {
		if (ownerPos.equals(localPos) && holder.getEntity() != null && holder.getEntity().level() instanceof ServerLevel level
				&& getStorageStack().get(ModCoreDataComponents.LINKED_STORAGE_ENDPOINT) instanceof LinkedStorageEndpointData endpoint) {
			LinkedStorageGroupsSavedData.get(level).manager().detachLostEndpoint(endpoint.groupId(), endpoint.endpointId());
		}
	}

	private void updateGroupStates() {
		if (contraption == null || contraption.entity == null || !(getStorageStack().getItem() instanceof BlockItem item)) {
			return;
		}
		contraption.getStorage().getAllItemStorages().forEach((pos, storage) -> {
			if (storage instanceof MountedTankStorage tank && tank.ownerPos.equals(ownerPos)) {
				StructureBlockInfo info = contraption.getBlocks().get(pos);
				BlockState state = item.getBlock().defaultBlockState().setValue(TankBlock.FACING, info.state().getValue(TankBlock.FACING))
						.setValue(TankBlock.FORM, info.state().getValue(TankBlock.FORM))
						.setValue(TankBlock.SHOW_TIER, getStorageStack().getOrDefault(ModDataComponents.SHOWS_TIER, true))
						.setValue(TankBlock.PACKED, holder.isPacked());
				contraption.entity.setBlock(pos, new StructureBlockInfo(pos, state, null));
			}
		});
	}

	@Override
	public boolean handleInteraction(ServerPlayer player, Contraption contraption, StructureBlockInfo info) {
		bind(contraption, info.pos());
		MountedTankStorage owner = owner();
		if (owner != this) {
			return owner.handleInteraction(player, contraption, contraption.getBlocks().get(ownerPos));
		}
		if (holder.isPacked()) {
			return false;
		}
		ItemStack held = player.getMainHandItem();
		if (held.getItem() instanceof EnderLinkerItem) {
			return EnderLinkerItem.tryLinkInteractionTarget(player, held, holder, contraption.entity.blockPosition())
					.map(result -> result == LinkedStorageService.LinkResult.SUCCESS).orElse(false);
		}
		if (held.getItem() instanceof StorageToolItem) {
			boolean handled = StorageHolderToolHandler.tryStorageToolInteract(held, holder) == InteractionResult.SUCCESS;
			if (handled) {
				updateGroupStates();
			}
			return handled;
		}
		if (held.getItem() instanceof StorageTierUpgradeItem tierUpgrade) {
			InteractionResult result = StorageHolderTierUpgradeHandler.upgrade(player, holder, held, tierUpgrade);
			if (result == InteractionResult.SUCCESS) {
				updateGroupStates();
			}
			return result != InteractionResult.PASS;
		}
		if (!(getStorageWrapper() instanceof TankStorageWrapper wrapper)) {
			return false;
		}
		if (held.getItem() instanceof UpgradeItemBase<?>
				&& StorageBlockBase.tryAddSingleUpgrade(player, InteractionHand.MAIN_HAND, held, getStorageWrapper())) {
			return true;
		}
		IStorageFluidHandler fluidHandler = holder.getTankFluidAccess(true);
		if (fluidHandler != null
				&& FluidUtil.interactWithFluidHandler(player, InteractionHand.MAIN_HAND, contraption.entity.blockPosition(), fluidHandler, null)) {
			return true;
		}
		return player.openMenu(
				new SophisticatedMenuProvider((id, inventory, pl) -> new MountedTankContainerMenu(id, pl, contraption.entity, localPos, this, wrapper),
						holder.getMenuDisplayName(getStorageStack().getHoverName())),
				buffer -> {
					buffer.writeInt(contraption.entity.getId());
					buffer.writeBlockPos(localPos);
					MountedTankContainerMenu.writeLinkedData(buffer, player, this);
				}).isPresent();
	}
}
