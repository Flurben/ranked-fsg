package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.filter.RankedFilter;
import dev.rankedfsg.filter.SeedSearch;
import net.minecraft.world.gen.GeneratorOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.File;
import java.util.Properties;
import java.util.Random;

/** Dedicated server (co-op): a new world with a blank level-seed gets a Ranked-filtered seed. */
@Mixin(GeneratorOptions.class)
public abstract class GeneratorOptionsMixin {
	@Redirect(method = "fromProperties", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextLong()J"))
	private static long rankedfsg$filteredSeed(Random random, Properties properties) {
		String levelType = String.valueOf(properties.getOrDefault("level-type", "default"));
		File levelDat = new File(String.valueOf(properties.getOrDefault("level-name", "world")), "level.dat");
		if (!RankedFsg.filterServerSeed || !String.valueOf(properties.get("level-seed")).isEmpty()
			|| !levelType.equalsIgnoreCase("default") || levelDat.exists()) {
			return random.nextLong();
		}
		RankedFsg.LOG.info("Searching for a Ranked-filtered seed for the new world...");
		RankedFsg.ensureStructureChecks();
		RankedFilter.Result r = SeedSearch.start(RankedFsg.threads).join();
		WorldPlans.register(r);
		RankedFsg.LOG.info("Filtered seed: {}", r);
		return r.seed;
	}
}
