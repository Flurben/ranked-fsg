package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.CatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: cat taming rolls draw from a seeded stream. */
@Mixin(CatEntity.class)
public abstract class CatEntityMixin {
	@Redirect(method = "interactMob", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$roll(Random random, int bound) {
		return Rng.nextInt((Entity) (Object) this, Rng.Type.CAT_TAME, random, bound);
	}
}
