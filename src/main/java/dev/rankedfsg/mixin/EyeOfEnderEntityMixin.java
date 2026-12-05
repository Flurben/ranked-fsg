package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EyeOfEnderEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

@Mixin(EyeOfEnderEntity.class)
public abstract class EyeOfEnderEntityMixin {
	/** Vanilla: {@code dropsItem = random.nextInt(5) > 0}. */
	@Redirect(method = "moveTowards", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$standardBreak(Random random, int bound) {
		Entity self = (Entity) (Object) this;
		if (!RankedFsg.standardizeRng || !(self.world instanceof ServerWorld)) return random.nextInt(bound);
		return RankedRng.eyeRoll((ServerWorld) self.world, bound);
	}
}
