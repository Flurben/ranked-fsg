package dev.rankedfsg;

import dev.rankedfsg.filter.SeedSearch;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Common entrypoint: loads config/ranked-fsg.properties (written with defaults on first launch). */
public final class RankedFsg implements ModInitializer {
	public static final Logger LOG = LogManager.getLogger("RankedFSG");

	public static int threads = SeedSearch.defaultThreads();
	/** Dedicated servers: pick a filtered seed when creating a new world with a blank level-seed. */
	public static boolean filterServerSeed = true;
	/** Ranked-style seed-based drops, barters and eye breaks. */
	public static boolean standardizeRng = true;

	/** Scratch space for template loading and probe worlds (inside the game folder, cleaned per probe). */
	public static Path scratchDir() {
		return FabricLoader.getInstance().getGameDir().resolve(".ranked-fsg");
	}

	/** Plugs Minecraft's jigsaw code into the filter; call before searching, once registries are loaded. */
	public static synchronized void ensureStructureChecks() {
		if (dev.rankedfsg.filter.RankedFilter.structureChecks != null) return;
		try {
			Files.createDirectories(scratchDir());
			dev.rankedfsg.filter.RankedFilter.structureChecks = dev.rankedfsg.layout.Layouts.create(scratchDir());
		} catch (IOException e) {
			LOG.error("Village/bastion layout checks unavailable", e);
		}
	}

	@Override
	public void onInitialize() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("ranked-fsg.properties");
		Properties p = new Properties();
		try {
			if (Files.exists(file)) {
				try (Reader r = Files.newBufferedReader(file)) { p.load(r); }
			}
			threads = Math.max(1, Integer.parseInt(p.getProperty("threads", String.valueOf(threads)).trim()));
			filterServerSeed = Boolean.parseBoolean(p.getProperty("filter_server_seed", String.valueOf(filterServerSeed)).trim());
			standardizeRng = Boolean.parseBoolean(p.getProperty("standardize_rng", String.valueOf(standardizeRng)).trim());
			p.remove("elo"); // older versions had an Elo setting; seeds always use Ranked's private-room mix now
			p.setProperty("threads", String.valueOf(threads));
			p.setProperty("filter_server_seed", String.valueOf(filterServerSeed));
			p.setProperty("standardize_rng", String.valueOf(standardizeRng));
			try (Writer w = Files.newBufferedWriter(file)) { p.store(w, "Ranked FSG"); }
		} catch (IOException | NumberFormatException e) {
			LOG.error("Could not read {}, using defaults", file, e);
		}
		LOG.info("Ranked FSG: threads={} filterServerSeed={} standardizeRng={}", threads, filterServerSeed, standardizeRng);
	}
}
