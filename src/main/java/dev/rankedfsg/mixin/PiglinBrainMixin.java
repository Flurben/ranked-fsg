package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Barters;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.mob.PiglinBrain;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** Ranked: barters roll from a seeded stream, then go through the 72-barter pearl and obsidian guarantee. */
@Mixin(PiglinBrain.class)
public abstract class PiglinBrainMixin {
	@Redirect(method = "getBarteredItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/loot/context/LootContext$Builder;build(Lnet/minecraft/loot/context/LootContextType;)Lnet/minecraft/loot/context/LootContext;"))
	private static LootContext rankedfsg$barterStream(LootContext.Builder builder, LootContextType type, PiglinEntity piglin) {
		if (Ranked.rng() && piglin.getServer() != null) builder.random(Rng.of(piglin.getServer()).get(Rng.Type.BARTER));
		return builder.build(type);
	}

	@Inject(method = "getBarteredItem", at = @At("RETURN"), cancellable = true)
	private static void rankedfsg$guarantee(PiglinEntity piglin, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (!Ranked.rng() || piglin.getServer() == null || cir.getReturnValue().isEmpty()) return;
		Rng rng = Rng.of(piglin.getServer());
		List<ItemStack> result = new ArrayList<>();
		result.add(Barters.guarantee(piglin, cir.getReturnValue().get(0), rng.get(Rng.Type.BARTER)));
		cir.setReturnValue(result);
	}
}
