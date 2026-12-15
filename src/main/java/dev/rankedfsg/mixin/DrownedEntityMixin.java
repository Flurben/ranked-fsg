package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/**
 * Ranked (Any%): drowned never spawn holding a trident. With Ranked's modified loot, drowned get a held item 20% of
 * the time instead of 10%, and a trident they picked up drops 1 in (6 - looting) times from a seeded stream.
 */
@Mixin(DrownedEntity.class)
public abstract class DrownedEntityMixin extends ZombieEntity {
	protected DrownedEntityMixin(EntityType<? extends ZombieEntity> type, World world) {
		super(type, world);
	}

	@Inject(method = "initEquipment", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/mob/DrownedEntity;equipStack(Lnet/minecraft/entity/EquipmentSlot;Lnet/minecraft/item/ItemStack;)V", ordinal = 0), cancellable = true)
	private void rankedfsg$noTrident(LocalDifficulty difficulty, CallbackInfo ci) {
		if (Ranked.filtered(this.world)) ci.cancel();
	}

	@ModifyConstant(method = "initEquipment", constant = @Constant(doubleValue = 0.9))
	private double rankedfsg$itemChance(double chance) {
		return Ranked.filtered(this.world) ? 0.8 : chance;
	}

	@Override
	protected void dropEquipment(DamageSource source, int lootingMultiplier, boolean allowDrops) {
		if (Ranked.filtered(this.world) && this.getServer() != null) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				ItemStack stack = this.getEquippedStack(slot);
				if (!stack.isEmpty() && !EnchantmentHelper.hasVanishingCurse(stack) && allowDrops && stack.getItem() == Items.TRIDENT) {
					Rng rng = Rng.of(this.getServer());
					if (rng.get(Rng.Type.TRIDENT_DROP).nextInt(6 - lootingMultiplier) == 0) {
						Random damage = rng.get(Rng.Type.TRIDENT_DURATION);
						stack.setDamage(stack.getMaxDamage() - damage.nextInt(1 + damage.nextInt(Math.max(stack.getMaxDamage() - 3, 1))));
						this.dropStack(stack);
					}
					this.equipStack(slot, ItemStack.EMPTY);
				}
			}
		}
		super.dropEquipment(source, lootingMultiplier, allowDrops);
	}
}
