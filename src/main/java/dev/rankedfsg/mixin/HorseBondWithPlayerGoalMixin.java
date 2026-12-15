package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.ai.goal.HorseBondWithPlayerGoal;
import net.minecraft.entity.passive.HorseBaseEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/** Ranked: horse taming rolls are nextFloat() * bound from a seeded stream; the goal stops while nobody rides. */
@Mixin(HorseBondWithPlayerGoal.class)
public abstract class HorseBondWithPlayerGoalMixin {
	@Shadow @Final private HorseBaseEntity horse;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$ridden(CallbackInfo ci) {
		if (Ranked.rng() && horse.getPassengerList().isEmpty()) ci.cancel();
	}

	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$tame(Random random, int bound) {
		return Ranked.rng() && horse.getServer() != null ? (int) (Rng.of(horse.getServer()).get(Rng.Type.HORSE_TAME).nextFloat() * bound) : random.nextInt(bound);
	}
}
