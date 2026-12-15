package dev.rankedfsg.ranked;

import dev.rankedfsg.mixin.ChunkCacheAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.ai.pathing.PathNodeNavigator;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.predicate.entity.LocationPredicate;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.chunk.ChunkCache;
import net.minecraft.world.gen.feature.StructureFeature;

import java.util.ArrayList;
import java.util.List;

/**
 * Ranked's "No Monster Spawn in Bastion" (on by default): no natural monster spawns inside bastion pieces or up to 2
 * blocks above the area around them, and zombified piglins without a target don't path onto bastion blocks.
 */
public final class Bastions {
	private static PathNodeType node;
	private static LocationPredicate inBastion;

	private Bastions() {}

	/** The node type for solid bastion blocks (added to PathNodeType by a mixin). */
	public static PathNodeType node() {
		if (node == null) node = PathNodeType.valueOf("RANKEDFSG_BASTION");
		return node;
	}

	public static boolean noSpawn(WorldAccess access, BlockPos pos, SpawnReason reason) {
		if (reason != SpawnReason.NATURAL) return false;
		World world = access.getWorld();
		if (!world.getDimension().hasCeiling() || !(world instanceof ServerWorld) || !Ranked.filtered(world)) return false;
		if (inBastion == null) inBastion = LocationPredicate.feature(StructureFeature.BASTION_REMNANT);
		if (inBastion.test((ServerWorld) world, pos.getX(), pos.getY(), pos.getZ())) return true;
		RankedWorld state = RankedWorld.of((ServerWorld) world);
		for (int i = 0; i < 3; i++) if (state.inBastion(pos.down(i))) return true;
		return false;
	}

	/** The area zombified piglins avoid: every piece box grown 6 sideways and 4 up and down, merged. */
	public static List<BlockBox> areas(List<StructurePiece> pieces) {
		List<BlockBox> boxes = new ArrayList<>();
		for (StructurePiece p : pieces) {
			BlockBox b = p.getBoundingBox();
			boxes.add(new BlockBox(b.minX - 6, b.minY - 4, b.minZ - 6, b.maxX + 6, b.maxY + 4, b.maxZ + 6));
		}
		return merge(boxes, 4);
	}

	/** Ranked's box merge: repeatedly joins boxes that (almost) contain each other or have (almost) matching faces. */
	static List<BlockBox> merge(List<BlockBox> boxes, int eps) {
		List<BlockBox> work = new ArrayList<>(boxes);
		List<BlockBox> done;
		boolean mergedAny;
		do {
			mergedAny = false;
			done = new ArrayList<>();
			while (!work.isEmpty()) {
				BlockBox current = work.remove(work.size() - 1);
				boolean merged = false;
				for (int i = 0; i < work.size(); i++) {
					BlockBox other = work.get(i);
					if (contains(current, other, eps) || contains(other, current, eps) || facesAlign(current, other, eps)) {
						work.remove(i);
						work.add(new BlockBox(Math.min(current.minX, other.minX), Math.min(current.minY, other.minY), Math.min(current.minZ, other.minZ),
							Math.max(current.maxX, other.maxX), Math.max(current.maxY, other.maxY), Math.max(current.maxZ, other.maxZ)));
						merged = mergedAny = true;
						break;
					}
				}
				if (!merged) done.add(current);
			}
			work = done;
		} while (mergedAny);
		return done;
	}

	private static boolean contains(BlockBox outer, BlockBox inner, int eps) {
		return inner.minX >= outer.minX - eps && inner.maxX <= outer.maxX + eps && inner.minY >= outer.minY - eps
			&& inner.maxY <= outer.maxY + eps && inner.minZ >= outer.minZ - eps && inner.maxZ <= outer.maxZ + eps;
	}

	private static boolean same(int min1, int max1, int min2, int max2, int eps) {
		return Math.abs(min1 - min2) <= eps && Math.abs((max1 - min1) - (max2 - min2)) <= eps;
	}

	private static boolean facesAlign(BlockBox a, BlockBox b, int eps) {
		boolean x = same(a.minY, a.maxY, b.minY, b.maxY, eps) && same(a.minZ, a.maxZ, b.minZ, b.maxZ, eps);
		boolean y = same(a.minX, a.maxX, b.minX, b.maxX, eps) && same(a.minZ, a.maxZ, b.minZ, b.maxZ, eps);
		boolean z = same(a.minX, a.maxX, b.minX, b.maxX, eps) && same(a.minY, a.maxY, b.minY, b.maxY, eps);
		return x || y || z;
	}

	/** Zombified piglin navigation: with a negative penalty for {@link #node()}, solid bastion blocks can't be walked on. */
	public static final class Navigation extends MobNavigation {
		public Navigation(MobEntity mob, World world) {
			super(mob, world);
		}

		@Override
		protected PathNodeNavigator createPathNodeNavigator(int range) {
			this.nodeMaker = new NodeMaker(this.entity);
			this.nodeMaker.setCanEnterOpenDoors(true);
			return new PathNodeNavigator(this.nodeMaker, range);
		}

		@Override
		protected boolean canWalkOnPath(PathNodeType type) {
			return (type != node() || !(this.entity.getPathfindingPenalty(type) < 0.0F)) && super.canWalkOnPath(type);
		}
	}

	static final class NodeMaker extends LandPathNodeMaker {
		private final MobEntity owner;

		NodeMaker(MobEntity owner) {
			this.owner = owner;
		}

		@Override
		public PathNodeType getDefaultNodeType(BlockView world, int x, int y, int z) {
			return landType(world, new BlockPos.Mutable(x, y, z), owner.getPathfindingPenalty(node()) < 0.0F);
		}

		/** Vanilla's land node type, where a solid bastion block (and standing on one) is {@link #node()}. */
		private static PathNodeType landType(BlockView world, BlockPos.Mutable pos, boolean active) {
			int x = pos.getX(), y = pos.getY(), z = pos.getZ();
			PathNodeType type = commonType(world, pos, active);
			if (type == PathNodeType.OPEN && y >= 1) {
				PathNodeType below = commonType(world, pos.set(x, y - 1, z), active);
				type = below != PathNodeType.WALKABLE && below != PathNodeType.OPEN && below != PathNodeType.WATER && below != PathNodeType.LAVA
					? PathNodeType.WALKABLE : PathNodeType.OPEN;
				if (below == PathNodeType.DAMAGE_FIRE) type = PathNodeType.DAMAGE_FIRE;
				if (below == PathNodeType.DAMAGE_CACTUS) type = PathNodeType.DAMAGE_CACTUS;
				if (below == PathNodeType.DAMAGE_OTHER) type = PathNodeType.DAMAGE_OTHER;
				if (below == PathNodeType.STICKY_HONEY) type = PathNodeType.STICKY_HONEY;
				if (below == node()) type = node();
			}
			if (type == PathNodeType.WALKABLE) type = getNodeTypeFromNeighbors(world, pos.set(x, y, z), type);
			return type;
		}

		private static PathNodeType commonType(BlockView view, BlockPos pos, boolean active) {
			BlockState state = view.getBlockState(pos);
			if (state.isAir()) return PathNodeType.OPEN;
			PathNodeType type = getCommonNodeType(view, pos);
			if (active && type == PathNodeType.BLOCKED) {
				Object world = view instanceof ChunkCache ? ((ChunkCacheAccessor) view).rankedfsg$getWorld() : view;
				if (world instanceof WorldAccess) world = ((WorldAccess) world).getWorld();
				if (world instanceof ServerWorld && RankedWorld.of((ServerWorld) world).inBastion(pos)) return node();
			}
			return type;
		}
	}
}
