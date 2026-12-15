package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonFight;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ranked: the dragon's starting direction comes from a stream. */
@Mixin(EnderDragonFight.class)
public abstract class EnderDragonFightMixin {
	@Shadow @Final private ServerWorld world;

	@Redirect(method = "createDragon", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/boss/dragon/EnderDragonEntity;refreshPositionAndAngles(DDDFF)V"))
	private void rankedfsg$angle(EnderDragonEntity dragon, double x, double y, double z, float yaw, float pitch) {
		dragon.refreshPositionAndAngles(x, y, z, yaw, pitch); // vanilla's call, with its own world random roll
		if (Ranked.rng()) dragon.refreshPositionAndAngles(0.0, 128.0, 0.0, Rng.of(world.getServer()).get(Rng.Type.DRAGON_ANGLE).nextFloat() * 360.0F, 0.0F);
	}
}
