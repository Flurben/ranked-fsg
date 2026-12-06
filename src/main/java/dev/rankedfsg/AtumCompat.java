package dev.rankedfsg;

import me.voidxwalker.autoreset.interfaces.ISeedStringHolder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.gen.GeneratorOptions;

/** Bits of Atum state this mod must keep in step. Touches Atum classes only when Atum is installed. */
public final class AtumCompat {
	private AtumCompat() {}

	/**
	 * Atum stores the seed text a world was made from on its GeneratorOptions and reads it for its F3 line (null
	 * crashes it). A rerolled seed gets new GeneratorOptions, so carry the text over, updated to the new seed.
	 */
	public static void copySeedString(GeneratorOptions from, GeneratorOptions to, long seed) {
		if (FabricLoader.getInstance().isModLoaded("atum")) Atum.copySeedString(from, to, seed);
	}

	private static final class Atum { // separate class: loaded (with Atum's interface) only behind the check above
		static void copySeedString(GeneratorOptions from, GeneratorOptions to, long seed) {
			String text = ((ISeedStringHolder) (Object) from).atum$getSeedString();
			if (text != null) ((ISeedStringHolder) (Object) to).atum$setSeedString(text.isEmpty() ? text : String.valueOf(seed));
		}
	}
}
