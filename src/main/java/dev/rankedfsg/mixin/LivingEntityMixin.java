package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.BlazeEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.HoglinEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.entity.passive.ChickenEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/**
 * Ranked: every mob's drops come from a seeded stream (its own for the mobs speedruns care about, else one per loot
 * table); iron golems drop exactly 4 iron; food side effects (rotten flesh hunger) come from a seeded stream.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Shadow protected PlayerEntity attackingPlayer;

	@Shadow public abstract Identifier getLootTable();

	@Inject(method = "dropLoot", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$ironGolem(DamageSource source, boolean causedByPlayer, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (Ranked.rng() && self instanceof IronGolemEntity) {
			self.dropStack(new ItemStack(Items.IRON_INGOT, 4));
			ci.cancel();
		}
	}

	@Redirect(method = "dropLoot", at = @At(value = "INVOKE", target = "Lnet/minecraft/loot/context/LootContext$Builder;build(Lnet/minecraft/loot/context/LootContextType;)Lnet/minecraft/loot/context/LootContext;"))
	private LootContext rankedfsg$dropStream(LootContext.Builder builder, LootContextType type, DamageSource source, boolean causedByPlayer) {
		MinecraftServer server = ((LivingEntity) (Object) this).getServer();
		if (Ranked.rng() && server != null) builder.random(stream(Rng.of(server), causedByPlayer));
		return builder.build(type);
	}

	private Random stream(Rng rng, boolean causedByPlayer) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self instanceof BlazeEntity && !self.getServer().getPlayerManager().getPlayerList().isEmpty()) return rng.get(Rng.Type.BLAZE);
		if (self instanceof EndermanEntity) return rng.get(Rng.Type.ENDERMAN);
		if (self instanceof HoglinEntity) return rng.get(Rng.Type.HOGLIN);
		if (self instanceof ChickenEntity) return rng.get(Rng.Type.CHICKEN);
		if (self instanceof SheepEntity) return rng.get(Rng.Type.SHEEP);
		if (self instanceof CowEntity) return rng.get(Rng.Type.COW); // mooshrooms too
		if (self instanceof PigEntity) return rng.get(Rng.Type.PIG);
		if (self instanceof SkeletonEntity) return rng.get(Rng.Type.SKELETON);
		if (self instanceof ShulkerEntity) return rng.get(Rng.Type.SHULKER);
		if (self instanceof WitherSkeletonEntity) {
			int looting = causedByPlayer && attackingPlayer != null ? EnchantmentHelper.getLooting(attackingPlayer) : 0;
			return rng.get(looting == 1 ? Rng.Type.WITHER_SKELETON_L1 : looting == 2 ? Rng.Type.WITHER_SKELETON_L2
				: looting == 3 ? Rng.Type.WITHER_SKELETON_L3 : Rng.Type.WITHER_SKELETON_L0);
		}
		if (self instanceof GhastEntity) return rng.get(Rng.Type.GHAST);
		return rng.get(getLootTable());
	}

	@Redirect(method = "applyFoodEffects", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$foodEffect(Random random) {
		float vanilla = random.nextFloat(); // Ranked keeps the vanilla draw, then uses its own
		MinecraftServer server = ((LivingEntity) (Object) this).getServer();
		return Ranked.rng() && server != null ? Rng.of(server).get(Rng.Type.FOOD_RANDOM).nextFloat() : vanilla;
	}
}
