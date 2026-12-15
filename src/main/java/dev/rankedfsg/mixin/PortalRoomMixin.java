package dev.rankedfsg.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rankedfsg.ranked.Ranked;
import net.minecraft.structure.StrongholdGenerator;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.ChunkRandom;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Random;

/**
 * Ranked: the filled end portal frames are the same in every stronghold: frame i has an eye when a random seeded from
 * the world seed and i (as the population seed of block i, 2i) rolls above 0.9. Vanilla's own roll still happens.
 */
@Mixin(StrongholdGenerator.PortalRoom.class)
public abstract class PortalRoomMixin {
	@WrapOperation(method = "generate", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$eye(Random random, Operation<Float> original, @Local(argsOnly = true) ServerWorldAccess world, @Local(ordinal = 1) int frame) {
		float vanilla = original.call(random);
		if (!Ranked.rngWorld(world.getWorld())) return vanilla;
		ChunkRandom eyes = new ChunkRandom(world.getSeed());
		eyes.setPopulationSeed(world.getSeed(), frame, frame * 2);
		return original.call(eyes);
	}
}
