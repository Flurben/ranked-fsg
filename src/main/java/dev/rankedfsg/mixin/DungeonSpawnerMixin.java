package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import net.minecraft.entity.EntityType;
import net.minecraft.world.gen.feature.DungeonFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked: zombie spawners are replaced with skeleton or spider spawners. */
@Mixin(DungeonFeature.class)
public abstract class DungeonSpawnerMixin {
	@Inject(method = "getMobSpawnerEntity", at = @At("RETURN"), cancellable = true)
	private void rankedfsg$noZombieSpawner(Random random, CallbackInfoReturnable<EntityType<?>> cir) {
		if (RankedFsg.standardizeRng && cir.getReturnValue() == EntityType.ZOMBIE) {
			cir.setReturnValue(random.nextBoolean() ? EntityType.SKELETON : EntityType.SPIDER);
		}
	}
}
