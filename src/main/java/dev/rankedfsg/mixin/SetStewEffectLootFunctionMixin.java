package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SuspiciousStewItem;
import net.minecraft.loot.UniformLootTableRange;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.function.SetStewEffectLootFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Ranked: suspicious stew effects come from a seeded stream and are never poison. After the vanilla roll, the effect
 * is picked again among the non-poison ones (sorted by colour) and its duration rolled from the stream.
 */
@Mixin(SetStewEffectLootFunction.class)
public abstract class SetStewEffectLootFunctionMixin {
	@Shadow @Final private Map<StatusEffect, UniformLootTableRange> effects;

	@Redirect(method = "process", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/SuspiciousStewItem;addEffectToStew(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/effect/StatusEffect;I)V"))
	private void rankedfsg$stew(ItemStack stew, StatusEffect effect, int duration, ItemStack stack, LootContext context) {
		if (!Ranked.rng()) {
			SuspiciousStewItem.addEffectToStew(stew, effect, duration);
			return;
		}
		Random random = Rng.of(context.getWorld().getServer()).get(Rng.Type.SUS_STEW);
		List<Map.Entry<StatusEffect, UniformLootTableRange>> choices = effects.entrySet().stream()
			.filter(e -> e.getKey() != StatusEffects.POISON)
			.sorted(Comparator.comparingInt(e -> e.getKey().getColor()))
			.collect(Collectors.toList());
		Map.Entry<StatusEffect, UniformLootTableRange> picked = choices.get(random.nextInt(choices.size()));
		int ticks = picked.getValue().next(random);
		if (!picked.getKey().isInstant()) ticks *= 20;
		SuspiciousStewItem.addEffectToStew(stew, picked.getKey(), ticks);
	}
}
