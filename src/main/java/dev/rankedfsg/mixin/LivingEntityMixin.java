package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.registry.Registry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

@Mixin(net.minecraft.entity.LivingEntity.class)
public abstract class LivingEntityMixin {
	/** Ranked standardizes these drops: blaze rods, pearls, animal and hoglin food. */
	private static final Set<EntityType<?>> RANKED_DROPS = new HashSet<>(Arrays.asList(EntityType.BLAZE,
		EntityType.ENDERMAN, EntityType.HOGLIN, EntityType.COW, EntityType.PIG, EntityType.SHEEP,
		EntityType.CHICKEN, EntityType.MOOSHROOM, EntityType.RABBIT));

	@Inject(method = "getLootContextBuilder", at = @At("RETURN"))
	private void rankedfsg$standardDrops(boolean causedByPlayer, DamageSource source, CallbackInfoReturnable<LootContext.Builder> cir) {
		Entity self = (Entity) (Object) this;
		if (RankedFsg.standardizeRng && RANKED_DROPS.contains(self.getType())) {
			cir.getReturnValue().random(RankedRng.stream((ServerWorld) self.world, "drop/" + Registry.ENTITY_TYPE.getId(self.getType())));
		}
	}

	/** Ranked: food side effects (rotten flesh hunger, etc.) standardized. */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "applyFoodEffects", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;"))
	private Random rankedfsg$foodEffects(net.minecraft.world.World world) {
		return RankedFsg.standardizeRng && world instanceof ServerWorld ? RankedRng.stream((ServerWorld) world, "food") : world.random;
	}

	/** Ranked: iron golems always drop exactly 4 iron. */
	@Inject(method = "dropLoot", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$golemIron(DamageSource source, boolean causedByPlayer, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (RankedFsg.standardizeRng && self.getType() == EntityType.IRON_GOLEM) {
			Random r = RankedRng.stream((ServerWorld) self.world, "drop/iron_golem");
			self.dropStack(new ItemStack(Items.IRON_INGOT, 4));
			int poppies = r.nextInt(3); // vanilla 0-2 poppies
			if (poppies > 0) self.dropStack(new ItemStack(Items.POPPY, poppies));
			ci.cancel();
		}
	}
}
