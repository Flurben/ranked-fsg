package dev.rankedfsg;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Hooks into Atum (the standard 1.16.1 auto-reset mod) when it is installed. */
public final class RankedFsgClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (FabricLoader.getInstance().isModLoaded("atum")) {
			AtumSeedProvider.register(); // separate class so Atum's API is only loaded when Atum is present
		} else {
			RankedFsg.LOG.warn("Atum is not installed: singleplayer worlds will not get filtered seeds.");
		}
	}
}
