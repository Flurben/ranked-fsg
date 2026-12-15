package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: a naturally spawned sheep's colour is seeded by its position; wool from shearing comes from a seeded stream. */
@Mixin(SheepEntity.class)
public abstract class SheepEntityMixin {
	@Redirect(method = "initialize", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldAccess;getRandom()Ljava/util/Random;"))
	private Random rankedfsg$color(WorldAccess world, WorldAccess w, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CompoundTag tag) {
		return Ranked.rng() && Ranked.byPosition(reason) ? new Random(((SheepEntity) (Object) this).getBlockPos().asLong()) : world.getRandom();
	}

	@Redirect(method = "sheared", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$wool(Random random, int bound) {
		SheepEntity self = (SheepEntity) (Object) this;
		return Ranked.rng() && self.getServer() != null ? Rng.of(self.getServer()).get(Rng.Type.SHEEP_SHEARS).nextInt(bound) : random.nextInt(bound);
	}
}
