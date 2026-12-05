package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.mob.PiglinBrain;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(PiglinBrain.class)
public abstract class PiglinBrainMixin {
	@Inject(method = "getBarteredItem", at = @At("HEAD"), cancellable = true)
	private static void rankedfsg$standardBarter(PiglinEntity piglin, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (RankedFsg.standardizeRng) cir.setReturnValue(RankedRng.nextBarter(piglin));
	}
}
