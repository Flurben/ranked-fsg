package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: primed TNT's initial push is seeded by its position. */
@Mixin(TntEntity.class)
public abstract class TntEntityMixin {
	@Redirect(method = "<init>(Lnet/minecraft/world/World;DDDLnet/minecraft/entity/LivingEntity;)V", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private Random rankedfsg$prime(World world, World w, double x, double y, double z, LivingEntity igniter) {
		return Ranked.rng() && world instanceof ServerWorld
			? Rng.of((ServerWorld) world).get(Rng.Type.TNT_PRIME_VELOCITY, ((TntEntity) (Object) this).getBlockPos(), world)
			: world.random;
	}
}
