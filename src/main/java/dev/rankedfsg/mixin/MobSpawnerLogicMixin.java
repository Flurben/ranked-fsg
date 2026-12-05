package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.MobSpawnerLogic;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: spawner (blaze, magma cube) positions and timings standardized per spawner. */
@Mixin(MobSpawnerLogic.class)
public abstract class MobSpawnerLogicMixin {
	@Shadow public abstract World getWorld();
	@Shadow public abstract BlockPos getPos();

	@Redirect(method = {"update", "updateSpawns"}, at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;"))
	private Random rankedfsg$spawnerRandom(World world) {
		if (!RankedFsg.standardizeRng || !(world instanceof ServerWorld)) return world.random;
		return RankedRng.spawner((ServerWorld) world, this.getPos());
	}
}
