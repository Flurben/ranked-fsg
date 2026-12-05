package dev.rankedfsg;

import dev.rankedfsg.filter.RankedFilter;
import dev.rankedfsg.filter.SeedSearch;
import me.voidxwalker.autoreset.Atum;
import me.voidxwalker.autoreset.api.seedprovider.AtumWaitingScreen;
import me.voidxwalker.autoreset.api.seedprovider.SeedProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Atum v2.x seed provider: always keeps the next filtered seed searching in the background. */
final class AtumSeedProvider implements SeedProvider {
	private CompletableFuture<RankedFilter.Result> next; // started on first use, once the game has fully loaded

	private synchronized CompletableFuture<RankedFilter.Result> next() {
		if (next == null) {
			RankedFsg.ensureStructureChecks();
			next = SeedSearch.start(RankedFsg.threads);
		}
		return next;
	}

	static void register() {
		Atum.setSeedProvider(new AtumSeedProvider());
	}

	@Override
	public synchronized Optional<String> getSeed() {
		if (!next().isDone()) return Optional.empty();
		CompletableFuture<RankedFilter.Result> done = next;
		next = SeedSearch.start(RankedFsg.threads);
		if (done.isCompletedExceptionally()) {
			done.exceptionally(e -> { RankedFsg.LOG.error("Seed search failed", e); return null; });
			return Optional.empty();
		}
		RankedFilter.Result r = done.join();
		WorldPlans.register(r);
		RankedFsg.LOG.info("Filtered seed: {}", r);
		return Optional.of(String.valueOf(r.seed));
	}

	@Override
	public void waitForSeed() {
		CompletableFuture<RankedFilter.Result> f;
		f = next();
		try { f.join(); } catch (RuntimeException ignored) { /* getSeed() logs and restarts */ }
	}

	@Override
	public AtumWaitingScreen getWaitingScreen() {
		return new AtumWaitingScreen(new LiteralText("Finding Ranked seed")) {
			@Override
			public void tick() {
				if (next().isDone()) continueWorldCreation();
			}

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
		};
	}
}
