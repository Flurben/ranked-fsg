package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.loot.condition.RandomChanceWithLootingLootCondition;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextParameters;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ranked's modified loot: wither skeleton skulls drop twice as often (5%, +2% per looting level). */
@Mixin(RandomChanceWithLootingLootCondition.class)
public abstract class RandomChanceWithLootingLootConditionMixin {
	@Shadow @Final private float chance;
	@Shadow @Final private float lootingMultiplier;

	@Inject(method = "test(Lnet/minecraft/loot/context/LootContext;)Z", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$skull(LootContext context, CallbackInfoReturnable<Boolean> cir) {
		if (!(context.get(LootContextParameters.THIS_ENTITY) instanceof WitherSkeletonEntity) || !Ranked.filtered(context.getWorld())) return;
		Entity killer = context.get(LootContextParameters.KILLER_ENTITY);
		int looting = killer instanceof LivingEntity ? EnchantmentHelper.getLooting((LivingEntity) killer) : 0;
		cir.setReturnValue(context.getRandom().nextFloat() < chance * 2 + looting * lootingMultiplier * 2);
	}
}
