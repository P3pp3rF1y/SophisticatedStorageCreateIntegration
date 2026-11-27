package net.p3pp3rf1y.sophisticatedstoragecreateintegration.storage;

import com.simibubi.create.content.contraptions.StructureTransform;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlock;
import net.p3pp3rf1y.sophisticatedstorage.block.TankForm;

public final class SophisticatedTankBlockTransformer {
	private SophisticatedTankBlockTransformer() {
	}

	public static BlockState transform(BlockState state, StructureTransform transform) {
		if (transform.mirror != null) {
			state = state.mirror(transform.mirror);
		}
		if (transform.rotationAxis == Direction.Axis.Y && transform.rotation != null) {
			state = state.rotate(transform.rotation);
		}
		return state.setValue(TankBlock.FORM, TankForm.SINGLE);
	}
}
