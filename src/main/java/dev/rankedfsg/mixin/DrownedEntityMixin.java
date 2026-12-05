package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.LocalDifficulty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ranked: drowned never spawn with a trident. */
@Mixin(DrownedEntity.class)
public abstract class DrownedEntityMixin {
	@Inject(method = "initEquipment", at = @At("TAIL"))
	private void rankedfsg$noTrident(LocalDifficulty difficulty, CallbackInfo ci) {
		MobEntity self = (MobEntity) (Object) this;
		if (RankedFsg.standardizeRng && self.getEquippedStack(EquipmentSlot.MAINHAND).getItem() == Items.TRIDENT) {
			self.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}
	}
}
