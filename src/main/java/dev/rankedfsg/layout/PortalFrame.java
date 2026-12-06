package dev.rankedfsg.layout;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;

import java.util.function.Function;

/** Where a ruined portal's frame can be finished into a working 2x3 portal, read from placed blocks. */
final class PortalFrame {
	private PortalFrame() {}

	/**
	 * Fewest obsidian to add for a 2x3 portal (10 frame blocks, no corners) that reuses this portal's frame: no crying
	 * obsidian in the frame, and nothing unminable (obsidian) in the opening. -1 if no such frame touches the portal.
	 */
	static int missingObsidian(Function<BlockPos, BlockState> world, BlockBox box) {
		int best = -1;
		for (boolean alongX : new boolean[]{true, false}) {
			for (int x = box.minX - 1; x <= box.maxX + 1; x++) {
				for (int z = box.minZ - 1; z <= box.maxZ + 1; z++) {
					for (int y = box.minY - 1; y <= box.maxY + 1; y++) {
						int present = present(world, new BlockPos(x, y, z), alongX);
						if (present > 0 && (best < 0 || 10 - present < best)) best = 10 - present;
					}
				}
			}
		}
		return best;
	}

	/** Obsidian already in the frame of a portal whose opening's bottom-left is {@code o}; -1 if blocked; 0 if none. */
	private static int present(Function<BlockPos, BlockState> world, BlockPos o, boolean alongX) {
		int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1, n = 0;
		for (int w = 0; w < 2; w++) for (int h = 0; h < 3; h++) {
			if (isObsidian(world.apply(o.add(w * dx, h, w * dz)))) return -1; // opening must be clearable
		}
		int[][] frame = {{0, -1}, {1, -1}, {0, 3}, {1, 3}, {-1, 0}, {-1, 1}, {-1, 2}, {2, 0}, {2, 1}, {2, 2}}; // {along, up}
		for (int[] f : frame) {
			BlockState s = world.apply(o.add(f[0] * dx, f[1], f[0] * dz));
			if (s.isOf(Blocks.CRYING_OBSIDIAN)) return -1;
			if (s.isOf(Blocks.OBSIDIAN)) n++;
		}
		return n;
	}

	private static boolean isObsidian(BlockState s) {
		return s.isOf(Blocks.OBSIDIAN) || s.isOf(Blocks.CRYING_OBSIDIAN);
	}

	/** Lava source blocks within {@code reach} blocks of the portal, for a bucket enter (one obsidian each). */
	static int lavaSources(Function<BlockPos, BlockState> world, BlockBox box, int reach) {
		int n = 0;
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int x = box.minX - reach; x <= box.maxX + reach; x++)
			for (int z = box.minZ - reach; z <= box.maxZ + reach; z++)
				for (int y = Math.max(1, box.minY - reach); y <= Math.min(255, box.maxY + reach); y++) {
					BlockState s = world.apply(m.set(x, y, z).toImmutable());
					if (s.isOf(Blocks.LAVA) && s.getFluidState().isStill()) n++;
				}
		return n;
	}
}
