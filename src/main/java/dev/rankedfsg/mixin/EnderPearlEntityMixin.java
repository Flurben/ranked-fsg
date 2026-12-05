package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: endermite spawns from pearls standardized per dimension. */
@Mixin(EnderPearlEntity.class)
public abstract class EnderPearlEntityMixin {
	@Redirect(method = "onCollision", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/projectile/thrown/EnderPearlEntity;random:Ljava/util/Random;"))
	private Random rankedfsg$endermite(EnderPearlEntity self) {
		Entity e = self;
		if (!RankedFsg.standardizeRng || !(e.world instanceof ServerWorld)) return ((EntityAccessor) e).rankedfsg$getRandom();
		return RankedRng.stream((ServerWorld) e.world, "endermite/" + e.world.getRegistryKey().getValue());
	}
}
