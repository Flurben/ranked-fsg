package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.EyeOfEnderEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ranked: eye of ender breaks come from a seeded stream (1 in 5, as vanilla), and the second throw never breaks. */
@Mixin(EyeOfEnderEntity.class)
public abstract class EyeOfEnderEntityMixin {
	@Shadow private boolean dropsItem;

	@Inject(method = "moveTowards", at = @At("TAIL"))
	private void rankedfsg$breakRoll(BlockPos pos, CallbackInfo ci) {
		EyeOfEnderEntity self = (EyeOfEnderEntity) (Object) this;
		if (!Ranked.rng() || self.getServer() == null) return;
		Rng rng = Rng.of(self.getServer());
		dropsItem = rng.eyeThrow() == 2 || rng.get(Rng.Type.EYE).nextInt(5) > 0;
	}
}
