package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.WorldPlans;
import dev.rankedfsg.filter.RankedFilter;
import dev.rankedfsg.filter.SeedSearch;
import dev.rankedfsg.layout.Probe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldGenerationProgressListener;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	private static final int MAX_REROLLS = 40;

	/**
	 * Before a filtered world is created: check the rules that need placed blocks (village and bastion chests,
	 * stables gaps, Nether open terrain) in throwaway probe worlds, and move to the next filtered seed until one passes.
	 */
	private boolean rankedfsg$newWorld;

	@Inject(method = "createWorlds", at = @At("HEAD"))
	private void rankedfsg$verifySeed(WorldGenerationProgressListener listener, CallbackInfo ci) {
		MinecraftServer server = (MinecraftServer) (Object) this;
		rankedfsg$newWorld = !server.getSaveProperties().getMainWorldProperties().isInitialized();
		if (!rankedfsg$newWorld) return; // existing world
		if (!(server.getSaveProperties() instanceof LevelProperties)) return;
		long started = System.currentTimeMillis();
		boolean overworldOk = false;
		for (int attempt = 0; attempt < MAX_REROLLS; attempt++) {
			GeneratorOptions options = server.getSaveProperties().getGeneratorOptions();
			long seed = options.getSeed();
			RankedFilter.Result result = WorldPlans.result(seed);
			if (result == null) return; // not a world this session filtered
			String failure;
			boolean netherFailed = false;
			try {
				failure = overworldOk ? null : Probe.checkOverworld(server, seed);
				if (failure == null) {
					overworldOk = true;
					failure = Probe.checkNether(server, seed);
					netherFailed = failure != null;
				}
			} catch (Exception e) {
				RankedFsg.LOG.error("Seed probe failed; keeping seed {}", seed, e);
				return;
			}
			if (failure == null) {
				RankedFsg.LOG.info("Seed {} passed the placed-block checks ({} rerolls, {} ms): {}", seed, attempt, System.currentTimeMillis() - started, Probe.LAST_BASTION.get());
				return;
			}
			RankedFsg.LOG.info("Seed {} rejected: {}; rerolling the {}", seed, failure, netherFailed ? "Nether" : "overworld");
			// the halves are independent: keep the side that passed
			RankedFilter.Result next = SeedSearch.reroll(RankedFsg.threads, result, !netherFailed, netherFailed).join();
			WorldPlans.register(next);
			RankedFsg.LOG.info("Filtered seed: {}", next);
			GeneratorOptions rerolled = new GeneratorOptions(next.seed, options.shouldGenerateStructures(), options.hasBonusChest(),
				GeneratorOptions.method_28608(DimensionType.method_28517(next.seed), GeneratorOptions.createOverworldGenerator(next.seed)));
			dev.rankedfsg.AtumCompat.copySeedString(options, rerolled, next.seed);
			((LevelPropertiesAccessor) server.getSaveProperties()).rankedfsg$setGeneratorOptions(rerolled);
		}
		RankedFsg.LOG.warn("No seed passed the placed-block checks after {} tries; using the last one", MAX_REROLLS);
	}

	/** End of world setup (spawn area generated): Ranked places the artificial lava pools queued during generation. */
	@Inject(method = "loadWorld", at = @At("TAIL"))
	private void rankedfsg$lavaPools(CallbackInfo ci) {
		MinecraftServer server = (MinecraftServer) (Object) this;
		if (rankedfsg$newWorld && dev.rankedfsg.ranked.Ranked.filtered(server)) dev.rankedfsg.ranked.LavaLakes.generateAll(server.getOverworld());
	}

	@Inject(method = "createWorlds", at = @At("TAIL"))
	private void rankedfsg$syncPlan(WorldGenerationProgressListener listener, CallbackInfo ci) {
		WorldPlans.sync(((MinecraftServer) (Object) this).getWorld(World.OVERWORLD));
		if (Boolean.getBoolean("rankedfsg.audit")) { // dev check: load every mixin target now so a broken hook fails loudly
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
			RankedFsg.LOG.info("Mixin audit passed");
		}
	}
}
