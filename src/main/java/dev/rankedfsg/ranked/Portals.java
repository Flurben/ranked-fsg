package dev.rankedfsg.ranked;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.Material;
import net.minecraft.block.NetherPortalBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ranked's "Modified Portal Behaviors" (on by default). Nether entry: the first trip is placed as if the portal were
 * at the spawn point, Y64, and later trips from near that first portal go the same way; trips back from near the
 * spawn's Nether side return to the first portal. Building a new portal: vanilla's search and build, with nether trees
 * treated as air and the orientation from a stream; until the player has both pearls and blaze items ("blind"), a
 * portal out of the Nether from Y48+ is searched and built at the overworld surface.
 */
public final class Portals {
	private static final Set<Block> NETHER_TREES = new HashSet<>(Arrays.asList(Blocks.WARPED_STEM, Blocks.WARPED_WART_BLOCK, Blocks.CRIMSON_STEM, Blocks.NETHER_WART_BLOCK));

	private Portals() {}

	private static RankedWorld state(ServerWorld any) {
		return RankedWorld.of(any.getServer().getOverworld());
	}

	/** Every server tick of a player: record the spawn point (first overworld tick). */
	public static void tick(ServerPlayerEntity player) {
		if (player.world.getRegistryKey() != World.OVERWORLD) return;
		RankedWorld s = state(player.getServerWorld());
		if (s.spawnPos == null) s.spawnPos = player.getBlockPos();
	}

	/** Every player tick: in the overworld after any dimension change, holding pearls and blaze items ends the blind rule. */
	public static void checkBlind(ServerPlayerEntity player) {
		RankedWorld s = state(player.getServerWorld());
		if (s.blinded || !s.traveled || player.world.getRegistryKey() != World.OVERWORLD) return;
		boolean pearl = false, blaze = false;
		for (List<ItemStack> part : Arrays.asList(player.inventory.main, player.inventory.offHand, player.inventory.armor)) {
			for (ItemStack stack : part) {
				Item item = stack.getItem();
				if (item == Items.ENDER_PEARL || item == Items.ENDER_EYE) pearl = true;
				if (item == Items.BLAZE_ROD || item == Items.BLAZE_POWDER || item == Items.ENDER_EYE) blaze = true;
			}
		}
		if (pearl && blaze) s.blinded = true;
	}

	/** Right after the player leaves the old world, before the position is scaled for the new one. */
	public static void beforeTravel(ServerPlayerEntity player, ServerWorld destination) {
		RankedWorld s = state(destination);
		s.traveled = true;
		if (player.world.getRegistryKey() == World.END || s.spawnPos == null) return;
		ChunkPos current = new ChunkPos(player.getBlockPos());
		if (player.world.getRegistryKey() == World.OVERWORLD) {
			if (s.actualPos == null || within9(new ChunkPos(s.actualPos), current)) {
				if (s.actualPos == null) s.actualPos = player.getBlockPos();
				player.refreshPositionAndAngles(s.spawnPos.getX(), 64.0, s.spawnPos.getZ(), player.yaw, player.pitch);
			}
		} else if (player.world.getRegistryKey() == World.NETHER) {
			ChunkPos overworldChunk = new ChunkPos(player.getBlockPos().getX() / 2, player.getBlockPos().getZ() / 2);
			if (s.actualPos != null && s.netherPos != null && within9(new ChunkPos(s.spawnPos), overworldChunk)) {
				player.refreshPositionAndAngles(s.actualPos.getX() / 8.0F, player.getY(), s.actualPos.getZ() / 8.0F, player.yaw, player.pitch);
			}
		}
	}

	private static boolean within9(ChunkPos center, ChunkPos pos) {
		return Math.abs(center.x - pos.x) <= 9 && Math.abs(center.z - pos.z) <= 9;
	}

	/** Then (any change of dimension): stand in the middle of the block. */
	public static void center(PlayerEntity player) {
		player.setPos(player.getBlockPos().getX() + 0.5, player.getY(), player.getBlockPos().getZ() + 0.5);
	}

	private static boolean air(ServerWorld world, BlockPos pos) {
		return NETHER_TREES.contains(world.getBlockState(pos).getBlock()) || world.isAir(pos);
	}

	private static boolean solid(BlockState state) {
		return !NETHER_TREES.contains(state.getBlock()) && state.getMaterial().isSolid();
	}

	/** Surface height (top non-air-ish block) of the column the search last looked at. */
	private static int top(ServerWorld world, BlockPos pos) {
		return world.getChunk(pos).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ());
	}

	/** Vanilla PortalForcer.createPortal with Ranked's changes (see the class comment). */
	public static boolean create(ServerWorld world, Entity entity) {
		int surfaceFrom = 0; // the blind rule's lowest surface height, 0 = off
		if (entity.world.getRegistryKey() == World.NETHER && !state(world).blinded && entity.getBlockPos().getY() >= 48) {
			surfaceFrom = MathHelper.clamp(entity.getBlockPos().getY() - 5, 0, 70);
		}
		boolean surface = surfaceFrom != 0;
		double best = -1.0;
		int ex = MathHelper.floor(entity.getX()), ey = MathHelper.floor(entity.getY()), ez = MathHelper.floor(entity.getZ());
		int bx = ex, by = ey, bz = ez, facing = 0;
		int start = Rng.of(world.getServer()).get(Rng.Type.PORTAL_ORIENTATION).nextInt(4);
		BlockPos.Mutable m = new BlockPos.Mutable();

		for (int x = ex - 16; x <= ex + 16; x++) {
			double dx = x + 0.5 - entity.getX();
			for (int z = ez - 16; z <= ez + 16; z++) {
				double dz = z + 0.5 - entity.getZ();
				column:
				for (int y = world.getDimensionHeight() - 1; y >= (surface ? top(world, m) - 3 : 0); y--) {
					if (!air(world, m.set(x, y, z))) continue;
					while (y > (surface ? top(world, m) - 1 : 0) && air(world, m.set(x, y - 1, z))) y--;
					for (int o = start; o < start + 4; o++) {
						int ax = o % 2, az = 1 - ax;
						if (o % 4 >= 2) {
							ax = -ax;
							az = -az;
						}
						for (int a = 0; a < 3; a++) {
							for (int b = 0; b < 4; b++) {
								for (int c = -1; c < 4; c++) {
									m.set(x + (b - 1) * ax + a * az, y + c, z + (b - 1) * az - a * ax);
									if (c < 0 && !solid(world.getBlockState(m)) || c >= 0 && !air(world, m)) continue column;
								}
							}
						}
						double dy = surface ? 0.0 : y + 0.5 - entity.getY();
						double dist = dx * dx + dy * dy + dz * dz;
						if (best < 0.0 || dist < best) {
							best = dist;
							bx = x;
							by = y;
							bz = z;
							facing = o % 4;
						}
					}
				}
			}
		}

		if (best < 0.0) {
			for (int x = ex - 16; x <= ex + 16; x++) {
				double dx = x + 0.5 - entity.getX();
				for (int z = ez - 16; z <= ez + 16; z++) {
					double dz = z + 0.5 - entity.getZ();
					column:
					for (int y = world.getDimensionHeight() - 1; y >= (surface ? top(world, m) - 3 : 0); y--) {
						if (!air(world, m.set(x, y, z))) continue;
						while (y > (surface ? top(world, m) - 1 : 0) && air(world, m.set(x, y - 1, z))) y--;
						for (int o = start; o < start + 2; o++) {
							int ax = o % 2, az = 1 - ax;
							for (int a = 0; a < 4; a++) {
								for (int c = -1; c < 4; c++) {
									m.set(x + (a - 1) * ax, y + c, z + (a - 1) * az);
									if (c < 0 && !solid(world.getBlockState(m)) || c >= 0 && !air(world, m)) continue column;
								}
							}
							double dy = surface ? 0.0 : y + 0.5 - entity.getY();
							double dist = dx * dx + dy * dy + dz * dz;
							if (best < 0.0 || dist < best) {
								best = dist;
								bx = x;
								by = y;
								bz = z;
								facing = o % 2;
							}
						}
					}
				}
			}
		}

		int x = bx, y = by, z = bz;
		int ax = facing % 2, az = 1 - ax;
		if (facing % 4 >= 2) {
			ax = -ax;
			az = -az;
		}
		if (best < 0.0) { // nowhere fits: build a platform
			y = MathHelper.clamp(by, 70, world.getDimensionHeight() - 10);
			if (surface) {
				int top = world.getChunk(new BlockPos(x, y, z)).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, x, z);
				if (top >= surfaceFrom && world.getFluidState(new BlockPos(x, top, z)).isEmpty()) y = top;
			}
			for (int a = -1; a <= 1; a++) {
				for (int b = 1; b < 3; b++) {
					for (int c = -1; c < 3; c++) {
						m.set(x + (b - 1) * ax + a * az, y + c, z + (b - 1) * az - a * ax);
						world.setBlockState(m, c < 0 ? Blocks.OBSIDIAN.getDefaultState() : Blocks.AIR.getDefaultState());
					}
				}
			}
		}
		for (int a = -1; a < 3; a++) {
			for (int c = -1; c < 4; c++) {
				if (a == -1 || a == 2 || c == -1 || c == 3) {
					m.set(x + a * ax, y + c, z + a * az);
					world.setBlockState(m, Blocks.OBSIDIAN.getDefaultState(), 3);
				}
			}
		}
		BlockState portal = Blocks.NETHER_PORTAL.getDefaultState().with(NetherPortalBlock.AXIS, ax == 0 ? Direction.Axis.Z : Direction.Axis.X);
		for (int a = 0; a < 2; a++) {
			for (int c = 0; c < 3; c++) {
				m.set(x + a * ax, y + c, z + a * az);
				if (entity.world.getRegistryKey() == World.OVERWORLD && state(world).netherPos == null) state(world).netherPos = m.toImmutable();
				world.setBlockState(m, portal, 18);
			}
		}
		return true;
	}
}
