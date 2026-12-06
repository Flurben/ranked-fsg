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
			next = SeedSearch.start(RankedFsg.threads);
		}
		CompletableFuture<RankedFilter.Result> current = next;
		// search the following seed once this one is done (also after a failure), never two at once
		next = current.handle((r, e) -> null).thenCompose(v -> SeedSearch.start(RankedFsg.threads));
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
				this.drawCenteredString(matrices, this.textRenderer, "Finding a Ranked-filtered seed... (Esc to cancel)", this.width / 2, this.height / 2, 0xFFFFFF);
				super.render(matrices, mouseX, mouseY, delta);
			}
		});
	}
}
