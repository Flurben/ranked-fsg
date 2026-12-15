package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: whether a landing ender pearl spawns an endermite comes from a seeded stream, separate per dimension. */
@Mixin(EnderPearlEntity.class)
public abstract class EnderPearlEntityMixin {
	@Redirect(method = "onCollision", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$endermite(Random random) {
		EnderPearlEntity self = (EnderPearlEntity) (Object) this;
		return Ranked.rng() && self.world instanceof ServerWorld ? Rng.of((ServerWorld) self.world).get(Rng.Type.ENDER_MITE).nextFloat() : random.nextFloat();
	}
}
