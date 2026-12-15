package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Bastions;
import dev.rankedfsg.ranked.Ranked;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HoglinEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked: a hoglin's baby roll is seeded by its position; no natural hoglin spawns in bastions. */
@Mixin(HoglinEntity.class)
public abstract class HoglinEntityMixin {
	@Redirect(method = "initialize", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$baby(Random random, WorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CompoundTag tag) {
		return Ranked.rng() && Ranked.byPosition(reason) ? new Random(((HoglinEntity) (Object) this).getBlockPos().asLong()).nextFloat() : random.nextFloat();
	}

	@Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true)
	private static void rankedfsg$bastion(EntityType<HoglinEntity> type, WorldAccess world, SpawnReason reason, BlockPos pos, Random random, CallbackInfoReturnable<Boolean> cir) {
		if (Bastions.noSpawn(world, pos, reason)) cir.setReturnValue(false);
	}
}
