package net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage;

import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.p3pp3rf1y.sophisticatedstorage.block.MovingTankContents;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlock;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlockEntity;
import net.p3pp3rf1y.sophisticatedstorage.block.TankForm;
import net.p3pp3rf1y.sophisticatedstorage.block.TankItemContents;
import net.p3pp3rf1y.sophisticatedstorage.init.ModDataComponents;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MountedTankLifecycle {
	private MountedTankLifecycle() {
	}

	public static void bind(Contraption contraption) {
		contraption.getStorage().getAllItemStorages().forEach((pos, storage) -> {
			if (storage instanceof MountedTankStorage tank) {
				tank.bind(contraption, pos);
			}
		});
		contraption.getStorage().getFluids().storages.forEach((pos, storage) -> {
			if (storage instanceof MountedTankFluidStorage tank) {
				tank.bind(contraption, pos);
			}
		});
	}

	public static Map<BlockPos, ItemStack> capture(Contraption contraption, Level level, BlockPos origin) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return Map.of();
		}
		Map<BlockPos, ItemStack> captured = new HashMap<>();
		Set<BlockPos> visited = new HashSet<>();
		Map<BlockPos, StructureBlockInfo> blocks = contraption.getBlocks();
		for (BlockPos local : new ArrayList<>(blocks.keySet())) {
			if (!(level.getBlockEntity(local.offset(origin)) instanceof TankBlockEntity segment)) {
				continue;
			}
			if (visited.contains(segment.getBlockPos())) {
				continue;
			}
			TankBlockEntity primary = segment.getPrimary().orElse(segment);
			if (!visited.add(primary.getBlockPos())) {
				continue;
			}
			captured.putAll(captureColumn(contraption, serverLevel, origin, primary, visited));
		}
		return captured;
	}

	public static void applyCaptured(Contraption contraption, Map<BlockPos, ItemStack> captured) {
		captured.forEach((ownerPos, snapshot) -> {
			int height = snapshot.getOrDefault(ModDataComponents.TANK_HEIGHT, 1);
			for (int index = 0; index < height; index++) {
				BlockPos pos = ownerPos.above(index);
				if (contraption.getStorage().getAllItemStorages().get(pos) instanceof MountedTankStorage mounted) {
					mounted.assign(ownerPos, index == 0 ? snapshot : ItemStack.EMPTY);
				}
			}
		});
	}

	public static void disassemble(Contraption contraption, Level level) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		Map<BlockPos, BlockPos> placed = new HashMap<>();
		Map<BlockPos, BlockPos> dropped = new HashMap<>();
		collectDisassemblyPositions(contraption, placed, dropped);
		contraption.getStorage().getAllItemStorages().forEach((local, storage) -> {
			if (storage instanceof MountedTankStorage tank && tank.getOwnerPos().equals(local)) {
				restoreColumn(serverLevel, local, tank.snapshot(serverLevel), placed, dropped);
			}
		});
	}

	private static Map<BlockPos, ItemStack> captureColumn(Contraption contraption, ServerLevel level, BlockPos origin, TankBlockEntity primary,
			Set<BlockPos> visited) {
		ItemStack snapshot = MovingTankContents.snapshot(primary, level.registryAccess());
		int height = snapshot.getOrDefault(ModDataComponents.TANK_HEIGHT, 1);
		List<TankBlockEntity> segments = detachColumnSegments(level, primary.getBlockPos(), height, visited);
		Map<BlockPos, ItemStack> captured = new HashMap<>();
		Map<BlockPos, StructureBlockInfo> blocks = contraption.getBlocks();
		for (int first = 0; first < height;) {
			BlockPos start = primary.getBlockPos().above(first);
			boolean moving = blocks.containsKey(start.subtract(origin));
			int end = first + 1;
			while (end < height && blocks.containsKey(primary.getBlockPos().above(end).subtract(origin)) == moving) {
				end++;
			}
			ItemStack slice = MovingTankContents.slice(snapshot, first, end - first);
			MovingTankContents.commitLinkedSlice(level, slice);
			if (moving) {
				captured.put(start.subtract(origin), slice);
				prepareMovingRun(contraption, origin, segments.subList(first, end));
			} else {
				segments.get(first).restoreMovingStack(slice);
			}
			first = end;
		}
		return captured;
	}

	private static List<TankBlockEntity> detachColumnSegments(ServerLevel level, BlockPos primaryPos, int height, Set<BlockPos> visited) {
		List<TankBlockEntity> segments = new ArrayList<>();
		for (int index = 0; index < height; index++) {
			BlockPos pos = primaryPos.above(index);
			segments.add((TankBlockEntity) level.getBlockEntity(pos));
			visited.add(pos);
		}
		// Clear all old absolute primary references before assigning either side of the split.
		segments.forEach(tank -> tank.configureGroup(1));
		return segments;
	}

	private static void prepareMovingRun(Contraption contraption, BlockPos origin, List<TankBlockEntity> segments) {
		for (int index = 0; index < segments.size(); index++) {
			TankBlockEntity segment = segments.get(index);
			BlockPos pos = segment.getBlockPos().subtract(origin);
			segment.suppressTransactionalRemoval();
			int segmentIndex = index;
			contraption.getBlocks().computeIfPresent(pos,
					(key, info) -> new StructureBlockInfo(info.pos(), info.state().setValue(TankBlock.FORM, TankForm.at(segmentIndex, segments.size())), null));
		}
	}

	private static void collectDisassemblyPositions(Contraption contraption, Map<BlockPos, BlockPos> placed, Map<BlockPos, BlockPos> dropped) {
		contraption.getStorage().getAllItemStorages().forEach((local, storage) -> {
			if (storage instanceof MountedTankStorage tank) {
				BlockPos dropPos = tank.takeDroppedPos();
				if (dropPos != null) {
					dropped.put(local, dropPos);
				}
				BlockPos pos = tank.takePlacedPos();
				if (pos != null) {
					placed.put(local, pos);
				}
			}
		});
	}

	private static void restoreColumn(ServerLevel level, BlockPos local, ItemStack snapshot, Map<BlockPos, BlockPos> placed, Map<BlockPos, BlockPos> dropped) {
		int height = snapshot.getOrDefault(ModDataComponents.TANK_HEIGHT, 1);
		for (int first = 0; first < height;) {
			BlockPos start = placed.get(local.above(first));
			if (start == null) {
				dropColumnSegment(level, dropped.get(local.above(first)), snapshot, first);
				first++;
				continue;
			}
			PlacedTankRun run = findVerticalRun(placed, local, start, first, height);
			ItemStack slice = MovingTankContents.slice(snapshot, first, run.endExclusive() - first);
			MovingTankContents.commitLinkedSlice(level, slice);
			TankBlockEntity primary = (TankBlockEntity) level.getBlockEntity(run.bottom());
			primary.restoreMovingStack(slice);
			first = run.endExclusive();
		}
	}

	private static void dropColumnSegment(ServerLevel level, @Nullable BlockPos pos, ItemStack snapshot, int index) {
		if (pos != null) {
			ItemStack slice = MovingTankContents.slice(snapshot, index, 1);
			MovingTankContents.commitLinkedSlice(level, slice);
			TankItemContents.prepareDrop(slice);
			Block.popResource(level, pos, slice);
		}
	}

	private static PlacedTankRun findVerticalRun(Map<BlockPos, BlockPos> placed, BlockPos local, BlockPos start, int first, int height) {
		int end = first + 1;
		BlockPos bottom = start;
		BlockPos previous = start;
		int direction = 0;
		while (end < height) {
			BlockPos next = placed.get(local.above(end));
			if (next == null || next.getX() != start.getX() || next.getZ() != start.getZ() || Math.abs(next.getY() - previous.getY()) != 1) {
				break;
			}
			int step = next.getY() - previous.getY();
			if (direction != 0 && direction != step) {
				break;
			}
			direction = step;
			if (next.getY() < bottom.getY()) {
				bottom = next;
			}
			previous = next;
			end++;
		}
		return new PlacedTankRun(end, bottom);
	}

	private record PlacedTankRun(int endExclusive, BlockPos bottom) {
	}
}
