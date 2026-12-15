package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.WorldAccess;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/**
 * Ranked: a spawner magma cube's size is seeded by its position; how many smaller slimes or magma cubes a death
 * splits into comes from a seeded stream per mob type and size step.
 */
@Mixin(SlimeEntity.class)
public abstract class SlimeEntityMixin {
	@Shadow public abstract int getSize();

	@Redirect(method = "initialize", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/mob/SlimeEntity;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private Random rankedfsg$size(SlimeEntity self, WorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CompoundTag tag) {
		if (Ranked.rng() && !world.getWorld().isClient && reason == SpawnReason.SPAWNER && self.getType() == EntityType.MAGMA_CUBE) {
			return Rng.of(world.getWorld().getServer()).get(Rng.Type.MAGMA_CUBE_SIZE, self.getBlockPos(), world.getWorld());
		}
		return ((EntityAccessor) self).rankedfsg$getRandom();
	}

	@Redirect(method = "remove", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$split(Random random, int bound) {
		SlimeEntity self = (SlimeEntity) (Object) this;
		if (!Ranked.rng() || self.getServer() == null) return random.nextInt(bound);
		return Rng.of(self.getServer()).get(getSize() > 2 ? Rng.Type.SLIME_SPLIT_BIG : Rng.Type.SLIME_SPLIT_MID, self.getType()).nextInt(bound);
	}
}
