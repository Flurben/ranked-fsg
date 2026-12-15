package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.RankedWorld;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.MobSpawnerEntry;
import net.minecraft.world.MobSpawnerLogic;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Ranked spawners: blaze spawn timings, entry picks and positions come from server-wide streams (the same spots for
 * every blaze spawner, turned with the fortress piece's facing); magma cube, silverfish and other spawners use
 * streams seeded by the spawner's position.
 */
@Mixin(MobSpawnerLogic.class)
public abstract class MobSpawnerLogicMixin {
	@Shadow private MobSpawnerEntry spawnEntry;
	@Shadow @Final private List<MobSpawnerEntry> spawnPotentials;
	@Shadow private int spawnRange;
	@Unique private Vec3d rankedfsg$spot;

	@Shadow public abstract World getWorld();

	@Shadow public abstract BlockPos getPos();

	/** kind 0: entry picks and spawn checks, 1: delays, 2: positions. */
	@Unique
	private Random rankedfsg$stream(World world, Optional<EntityType<?>> type, int kind) {
		Rng rng = Rng.of(world.getServer());
		if (type.map(t -> t == EntityType.BLAZE).orElse(false)) {
			return rng.get(kind == 0 ? Rng.Type.BLAZE_SPAWN : kind == 1 ? Rng.Type.BLAZE_SPAWN_COOLDOWN : Rng.Type.BLAZE_SPAWN_POSITION);
		}
		if (type.map(t -> t == EntityType.MAGMA_CUBE).orElse(false)) return rng.get(Rng.Type.MAGMA_CUBE_SPAWN, getPos(), world);
		if (type.map(t -> t == EntityType.SILVERFISH).orElse(false)) return rng.get(Rng.Type.SILVERFISH_SPAWN, getPos(), world);
		return type.isPresent() ? rng.get(Rng.Type.ETC_MOBS_SPAWNER, getPos(), world) : world.random;
	}

	@Unique
	private Random rankedfsg$current(World world, int kind) {
		if (!Ranked.rng() || !(world instanceof ServerWorld)) return world.random;
		return rankedfsg$stream(world, EntityType.fromTag(spawnEntry.getEntityTag()), kind);
	}

	@Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getRandom()Ljava/util/Random;"))
	private Random rankedfsg$spawnCheck(World world) {
		return rankedfsg$current(world, 0);
	}

	@Redirect(method = "updateSpawns", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD, ordinal = 0))
	private Random rankedfsg$delay(World world) {
		return rankedfsg$current(world, 1);
	}

	@Redirect(method = "updateSpawns", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD, ordinal = 1))
	private Random rankedfsg$pick(World world) {
		return rankedfsg$current(world, 0);
	}

	/** Loading a spawner picks its entry from the stream of the first known mob in its potentials. */
	@Redirect(method = "fromTag", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private Random rankedfsg$loadPick(World world) {
		if (!Ranked.rng() || !(world instanceof ServerWorld)) return world.random;
		for (MobSpawnerEntry entry : spawnPotentials) {
			Optional<EntityType<?>> type = EntityType.fromTag(entry.getEntityTag());
			if (type.isPresent()) return rankedfsg$stream(world, type, 0);
		}
		return world.random;
	}

	/** Before each spawn attempt: the attempt's spot, from the position stream, turned to the spawner's facing. */
	@Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/ListTag;size()I"))
	private int rankedfsg$spot(ListTag pos) {
		int given = pos.size();
		World world = getWorld();
		if (!Ranked.rng() || !(world instanceof ServerWorld)) {
			rankedfsg$spot = null;
			return given;
		}
		BlockPos spawner = getPos();
		Direction facing = RankedWorld.of((ServerWorld) world).spawnerFacing(spawner);
		Random r = rankedfsg$current(world, 2);
		double x = (r.nextDouble() - r.nextDouble()) * spawnRange;
		double y = r.nextInt(3);
		double z = (r.nextDouble() - r.nextDouble()) * spawnRange;
		if (facing.getDirection() == Direction.AxisDirection.NEGATIVE) {
			x = -x;
			z = -z;
		}
		if (facing.getAxis() == Direction.Axis.X) {
			double t = x;
			x = z;
			z = -t;
		}
		rankedfsg$spot = new Vec3d(given >= 1 ? pos.getDouble(0) : spawner.getX() + 0.5 + x,
			given >= 2 ? pos.getDouble(1) : spawner.getY() - 1 + y,
			given >= 3 ? pos.getDouble(2) : spawner.getZ() + 0.5 + z);
		return given;
	}

	@ModifyVariable(method = "update", at = @At("STORE"), ordinal = 0, slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;getList(Ljava/lang/String;I)Lnet/minecraft/nbt/ListTag;")))
	private double rankedfsg$spotX(double x) {
		return rankedfsg$spot != null ? rankedfsg$spot.x : x;
	}

	@ModifyVariable(method = "update", at = @At("STORE"), ordinal = 1, slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;getList(Ljava/lang/String;I)Lnet/minecraft/nbt/ListTag;")))
	private double rankedfsg$spotY(double y) {
		return rankedfsg$spot != null ? rankedfsg$spot.y : y;
	}

	@ModifyVariable(method = "update", at = @At("STORE"), ordinal = 2, slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;getList(Ljava/lang/String;I)Lnet/minecraft/nbt/ListTag;")))
	private double rankedfsg$spotZ(double z) {
		return rankedfsg$spot != null ? rankedfsg$spot.z : z;
	}
}
