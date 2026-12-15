package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.ItemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: a dropped item's initial spin and velocity are seeded by where it appears. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Redirect(method = "<init>(Lnet/minecraft/world/World;DDD)V", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/ItemEntity;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private Random rankedfsg$velocity(ItemEntity self, World world, double x, double y, double z) {
		return Ranked.rng() && world instanceof ServerWorld
			? Rng.of((ServerWorld) world).get(Rng.Type.ITEM_DROP_VELOCITY, self.getBlockPos(), world)
			: ((EntityAccessor) self).rankedfsg$getRandom();
	}
}
