package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: zombie villager curing times draw from a seeded stream. */
@Mixin(ZombieVillagerEntity.class)
public abstract class ZombieVillagerEntityMixin {
	@Redirect(method = "interactMob", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$roll(Random random, int bound) {
		return Rng.nextInt((Entity) (Object) this, Rng.Type.VILLAGE_CURING, random, bound);
	}
}
