package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: whether a naturally spawned animal is a baby is seeded by its position. */
@Mixin(PassiveEntity.class)
public abstract class PassiveEntityMixin {
	@Redirect(method = "initialize", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$baby(Random random, WorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CompoundTag tag) {
		return Ranked.rng() && Ranked.byPosition(reason) ? new Random(((PassiveEntity) (Object) this).getBlockPos().asLong()).nextFloat() : random.nextFloat();
	}
}
