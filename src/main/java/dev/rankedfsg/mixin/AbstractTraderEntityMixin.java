package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractTraderEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.registry.Registry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: villager trades standardized, one stream per profession and level. */
@Mixin(AbstractTraderEntity.class)
public abstract class AbstractTraderEntityMixin {
	@Redirect(method = "fillRecipesFromPool", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/passive/AbstractTraderEntity;random:Ljava/util/Random;"))
	private Random rankedfsg$trades(AbstractTraderEntity self) {
		Entity e = self;
		if (!RankedFsg.standardizeRng || !(self instanceof VillagerEntity) || !(e.world instanceof ServerWorld)) return ((EntityAccessor) e).rankedfsg$getRandom();
		VillagerEntity v = (VillagerEntity) self;
		return RankedRng.stream((ServerWorld) e.world, "trades/" + Registry.VILLAGER_PROFESSION.getId(v.getVillagerData().getProfession())
			+ "/" + v.getVillagerData().getLevel());
	}
}
