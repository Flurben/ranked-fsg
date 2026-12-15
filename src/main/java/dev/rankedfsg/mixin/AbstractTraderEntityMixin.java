package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.passive.AbstractTraderEntity;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOffers;
import net.minecraft.village.TraderOfferList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Ranked: villager and wandering trader offers are picked and rolled from one seeded stream (vanilla's method). */
@Mixin(AbstractTraderEntity.class)
public abstract class AbstractTraderEntityMixin {
	@Inject(method = "fillRecipesFromPool", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$offers(TraderOfferList offers, TradeOffers.Factory[] pool, int count, CallbackInfo ci) {
		AbstractTraderEntity self = (AbstractTraderEntity) (Object) this;
		if (!Ranked.rng() || self.getServer() == null) return;
		Random random = Rng.of(self.getServer()).get(Rng.Type.TRADE);
		Set<Integer> picked = new HashSet<>();
		if (pool.length > count) {
			while (picked.size() < count) picked.add(random.nextInt(pool.length));
		} else {
			for (int i = 0; i < pool.length; i++) picked.add(i);
		}
		for (Integer i : picked) {
			TradeOffer offer = pool[i].create(self, random);
			if (offer != null) offers.add(offer);
		}
		ci.cancel();
	}
}
