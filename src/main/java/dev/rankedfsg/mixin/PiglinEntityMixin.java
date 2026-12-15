package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Bastions;
import dev.rankedfsg.ranked.Ranked;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Ranked: a naturally spawned piglin's baby roll, weapon, armour and enchantments come from one random seeded by its
 * position; no natural piglin spawns in bastions.
 */
@Mixin(PiglinEntity.class)
public abstract class PiglinEntityMixin extends HostileEntity {
	@Unique private Random rankedfsg$gear;

	protected PiglinEntityMixin(EntityType<? extends HostileEntity> type, World world) {
		super(type, world);
	}

	@Inject(method = "initialize", at = @At("HEAD"))
	private void rankedfsg$seedGear(WorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CompoundTag tag,
			CallbackInfoReturnable<EntityData> cir) {
		// other spawn reasons: Ranked still routes these rolls through the piglin's own random
		if (Ranked.rng()) rankedfsg$gear = Ranked.byPosition(reason) ? new Random(this.getBlockPos().asLong() + 4262064045L) : this.random;
	}

	@Redirect(method = {"initialize", "equipAtChance", "makeInitialWeapon"}, at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$gearRoll(Random random) {
		return rankedfsg$gear != null ? rankedfsg$gear.nextFloat() : random.nextFloat();
	}

	/** MobEntity's enchantment roll, with the position random. */
	@Override
	protected void updateEnchantments(LocalDifficulty difficulty) {
		Random r = rankedfsg$gear != null ? rankedfsg$gear : this.random;
		float f = difficulty.getClampedLocalDifficulty();
		if (!this.getMainHandStack().isEmpty() && r.nextFloat() < 0.25F * f) {
			this.equipStack(EquipmentSlot.MAINHAND, EnchantmentHelper.enchant(r, this.getMainHandStack(), (int) (5.0F + f * r.nextInt(18)), false));
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot.getType() != EquipmentSlot.Type.ARMOR) continue;
			ItemStack stack = this.getEquippedStack(slot);
			if (!stack.isEmpty() && r.nextFloat() < 0.5F * f) {
				this.equipStack(slot, EnchantmentHelper.enchant(r, stack, (int) (5.0F + f * r.nextInt(18)), false));
			}
		}
	}

	@Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true)
	private static void rankedfsg$bastion(EntityType<PiglinEntity> type, WorldAccess world, SpawnReason reason, BlockPos pos, Random random, CallbackInfoReturnable<Boolean> cir) {
		if (Bastions.noSpawn(world, pos, reason)) cir.setReturnValue(false);
	}
}
