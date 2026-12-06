package dev.rankedfsg;

import dev.rankedfsg.filter.RankedFilter;
import dev.rankedfsg.filter.SeedSearch;
import me.voidxwalker.autoreset.Atum;
import me.voidxwalker.autoreset.api.seedprovider.AtumWaitingScreen;
import me.voidxwalker.autoreset.api.seedprovider.SeedProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Atum 2.7+ seed provider. Atum asks once per reset and shows the waiting screen until the future completes; the
 * next seed starts searching as soon as the current one is handed out, so resets are usually instant.
 */
final class AtumSeedProvider implements SeedProvider {
	private CompletableFuture<RankedFilter.Result> next; // started on first use, once the game has fully loaded
	// where the running search started, for the waiting screen's stats
	private volatile long searchStartMs, searchStartStructure, searchStartFull;

	private CompletableFuture<RankedFilter.Result> startSearch() {
		searchStartMs = System.currentTimeMillis();
		searchStartStructure = RankedFilter.STRUCTURE_SEEDS.sum();
		searchStartFull = RankedFilter.FULL_SEEDS.sum();
		return SeedSearch.start(RankedFsg.threads);
	}

	static void register() {
		Atum.setSeedProvider(new AtumSeedProvider());
		int resets = Integer.getInteger("rankedfsg.autoreset", 0);
		if (resets > 0) devAutoReset(resets);
	}

	/** Dev testing only (-Drankedfsg.autoreset=N): reset from the title screen, then N-1 more times, 10 s in each world. */
	private static void devAutoReset(int resets) {
		Thread t = new Thread(() -> {
			MinecraftClient client = MinecraftClient.getInstance();
			int left = resets;
			long inWorldSince = 0;
			try {
				while (left > 0) {
					Thread.sleep(1000);
					if (client.currentScreen instanceof TitleScreen && left == resets) {
						left--;
						client.execute(Atum::createNewWorld);
					} else if (client.player == null) {
						inWorldSince = 0;
					} else if (inWorldSince == 0) {
						inWorldSince = System.currentTimeMillis();
					} else if (System.currentTimeMillis() - inWorldSince > 10_000) {
						left--;
						inWorldSince = 0;
						client.execute(Atum::scheduleReset);
					}
				}
			} catch (InterruptedException ignored) {
			}
		}, "Ranked FSG dev auto-reset");
		t.setDaemon(true);
		t.start();
	}

	@Override
	public synchronized CompletableFuture<String> requestSeed() {
		if (next == null) {
			RankedFsg.ensureStructureChecks();
			next = startSearch();
		}
		CompletableFuture<RankedFilter.Result> current = next;
		// search the following seed once this one is done (also after a failure), never two at once
		next = current.handle((r, e) -> null).thenCompose(v -> startSearch());
		return current.thenApply(r -> {
			WorldPlans.register(r); // before Atum creates the world with this seed
			RankedFsg.LOG.info("Filtered seed: {}", r);
			return String.valueOf(r.seed);
		});
	}

	@Override
	public void onFail(Throwable t) {
		RankedFsg.LOG.error("Ranked seed search failed", t);
	}

	@Override
	public Optional<AtumWaitingScreen> getWaitingScreen() {
		return Optional.of(new AtumWaitingScreen(new LiteralText("Finding Ranked seed")) {
			@Override
			public boolean shouldCloseOnEsc() {
				return true;
			}

			@Override
			public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
				this.renderBackground(matrices);
				double secs = Math.max(0.001, (System.currentTimeMillis() - searchStartMs) / 1000.0);
				long structure = RankedFilter.STRUCTURE_SEEDS.sum() - searchStartStructure;
				long full = RankedFilter.FULL_SEEDS.sum() - searchStartFull;
				String[] lines = {
					"Finding a Ranked-filtered seed... (Esc to cancel)",
					"",
					String.format("Structure seeds checked: %,d (%,.0f/s)", structure, structure / secs),
					String.format("Full seeds checked: %,d (%,.0f/s)", full, full / secs),
					String.format("Time: %.1f s on %d threads", secs, RankedFsg.threads),
				};
				int y = this.height / 2 - lines.length * 6;
				for (String line : lines) {
					this.drawCenteredString(matrices, this.textRenderer, line, this.width / 2, y, line == lines[0] ? 0xFFFFFF : 0xA0A0A0);
					y += 12;
				}
				super.render(matrices, mouseX, mouseY, delta);
			}
		});
	}
}
