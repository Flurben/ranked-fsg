package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.gen.PhantomSpawner;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: phantom spawn timing and groups come from a seeded stream. */
@Mixin(PhantomSpawner.class)
public abstract class PhantomSpawnerMixin {
	@Redirect(method = "spawn", at = @At(value = "FIELD", target = "Lnet/minecraft/server/world/ServerWorld;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private Random rankedfsg$phantoms(ServerWorld world) {
		return Ranked.rng() ? Rng.of(world.getServer()).get(Rng.Type.PHANTOM) : world.random;
	}
}
