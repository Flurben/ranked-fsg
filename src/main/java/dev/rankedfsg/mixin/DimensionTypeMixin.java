package dev.rankedfsg.mixin;

import dev.rankedfsg.NetherSeeds;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** New worlds (server.properties, default options): the Nether generator gets the filtered Nether seed. */
@Mixin(DimensionType.class)
public abstract class DimensionTypeMixin {
	@ModifyVariable(method = "createNetherGenerator", at = @At("HEAD"), argsOnly = true)
	private static long rankedfsg$netherSeed(long seed) {
		return NetherSeeds.netherFor(seed);
	}
}
