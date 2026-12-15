package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.explosion.ExplosionBehavior;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/**
 * Ranked: an explosion's randomness (which blocks break, drops) is seeded by its centre. Ranked 6.1.1 draws it from
 * the stream type it uses for primed TNT, so this does too.
 */
@Mixin(Explosion.class)
public abstract class ExplosionMixin {
	@Shadow @Final @Mutable private Random random;

	@Inject(method = "<init>(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/damage/DamageSource;Lnet/minecraft/world/explosion/ExplosionBehavior;DDDFZLnet/minecraft/world/explosion/Explosion$DestructionType;)V", at = @At("TAIL"))
	private void rankedfsg$seed(World world, Entity entity, DamageSource source, ExplosionBehavior behavior, double x, double y, double z,
			float power, boolean createFire, Explosion.DestructionType type, CallbackInfo ci) {
		if (Ranked.rng() && world instanceof ServerWorld) this.random = Rng.of((ServerWorld) world).get(Rng.Type.TNT_PRIME_VELOCITY, new BlockPos(x, y, z), world);
	}

	@Redirect(method = {"collectBlocksAndDamageEntities", "affectWorld"}, at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private Random rankedfsg$worldRandom(World world) {
		return Ranked.rng() && world instanceof ServerWorld ? this.random : world.random;
	}
}
