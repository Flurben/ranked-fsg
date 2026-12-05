package dev.rankedfsg.mixin;

import com.google.common.collect.Iterables;
import dev.rankedfsg.RankedFsg;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.loot.UniformLootTableRange;
import net.minecraft.loot.function.SetStewEffectLootFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;

/**
 * Ranked: suspicious stew never gives poison. Poison is swapped for the next effect in the list rather than rerolled,
 * so the chest's loot random is consumed exactly as in vanilla and the rest of the chest is unchanged.
 */
@Mixin(SetStewEffectLootFunction.class)
public abstract class SetStewEffectLootFunctionMixin {
	@Shadow @Final private Map<StatusEffect, UniformLootTableRange> effects;

	@ModifyVariable(method = "process", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
	private int rankedfsg$noPoison(int index) {
		if (RankedFsg.standardizeRng && Iterables.get(this.effects.keySet(), index) == StatusEffects.POISON && this.effects.size() > 1) {
			return (index + 1) % this.effects.size();
		}
		return index;
	}
}
