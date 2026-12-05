package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MagmaCubeEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: magma cube split counts, and the sizes of magma cubes from spawners, standardized. */
@Mixin(SlimeEntity.class)
public abstract class SlimeEntityMixin {
	@Redirect(method = "remove", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/mob/SlimeEntity;random:Ljava/util/Random;"))
	private Random rankedfsg$split(SlimeEntity self) {
		Entity e = self;
		if (!RankedFsg.standardizeRng || !(self instanceof MagmaCubeEntity) || !(e.world instanceof ServerWorld)) return ((EntityAccessor) e).rankedfsg$getRandom();
		return RankedRng.stream((ServerWorld) e.world, "magma_cube/split");
	}

	@Redirect(method = "initialize", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/mob/SlimeEntity;random:Ljava/util/Random;"))
	private Random rankedfsg$size(SlimeEntity self, WorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CompoundTag tag) {
		Entity e = self;
		if (!RankedFsg.standardizeRng || !(self instanceof MagmaCubeEntity) || reason != SpawnReason.SPAWNER || !(e.world instanceof ServerWorld)) return ((EntityAccessor) e).rankedfsg$getRandom();
		return RankedRng.stream((ServerWorld) e.world, "magma_cube/spawner_size");
	}
}
