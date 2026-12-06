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
 * Atum lets a mod set the provider only once, so this one stays registered and has two modes: filtered seeds for a
 * run started with the Ranked button, Atum's own provider for a run started with Atum's button.
 */
public final class AtumSeedProvider implements SeedProvider {
	private static volatile boolean filtered; // this run uses Ranked seeds; chosen on the title screen
	private final SeedProvider atumDefault = Atum.getSeedProvider(); // read before ours replaces it
	private CompletableFuture<RankedFilter.Result> next; // started on first use, once the game has fully loaded
	// where the running search started, for the waiting screen's stats
	private volatile long searchStartMs, searchStartStructure, searchStartFull;

	private CompletableFuture<RankedFilter.Result> startSearch() {
		searchStartMs = System.currentTimeMillis();
		searchStartStructure = RankedFilter.STRUCTURE_SEEDS.sum();
		searchStartFull = RankedFilter.FULL_SEEDS.sum();
		return SeedSearch.start(RankedFsg.threads);
	}

	/** An Atum run with Ranked seeds is going on (the pause menu then offers the next Ranked seed). */
	public static boolean isFilteredRun() {
		return filtered && Atum.isRunning();
	}

	/** Ranked button on the title screen: start an Atum run with filtered seeds. */
	public static void startFilteredRun() {
		filtered = true;
		Atum.scheduleReset();
	}

	/**
	 * Title screen about to open, before its init where Atum decides to reset again: leaving a Ranked run normally
	 * ends it and stays on the title screen, like Atum's Hotkey Only Mode; Atum's reset hotkey still resets.
	 */
	public static void beforeTitleScreen() {
		if (filtered && Atum.isRunning() && !Atum.isResetScheduled()) Atum.stopRunning();
	}

	/** Title screen opened: a run that ended goes back to Atum's own seeds unless the Ranked button is used again. */
	public static void onTitleScreen() {
		if (!Atum.isRunning()) filtered = false;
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
					if (client.currentScreen instanceof TitleScreen && client.getOverlay() == null && left == resets) {
						left--;
						Thread.sleep(2000); // let the title screen fade in, then keep a screenshot of it
						devScreenshot(client, "rankedfsg-title.png");
						Thread.sleep(500);
						// -Drankedfsg.autoreset.atum=true starts with Atum's own button instead (normal seeds)
						client.execute(Boolean.getBoolean("rankedfsg.autoreset.atum") ? Atum::scheduleReset : AtumSeedProvider::startFilteredRun);
					} else if (client.player == null) {
						inWorldSince = 0;
					} else if (inWorldSince == 0) {
						inWorldSince = System.currentTimeMillis();
					} else if (System.currentTimeMillis() - inWorldSince > 10_000) {
						left--;
						inWorldSince = 0;
						// what Atum's F3 lines read (it crashed on a null seed text after a reroll)
						client.execute(() -> { // reflection: AtumConfig's type needs SpeedrunAPI, not on the compile classpath
							try {
								Object config = Atum.class.getField("config").get(null);
								RankedFsg.LOG.info("dev F3 check: {}", config.getClass().getMethod("getDebugText").invoke(config));
							} catch (ReflectiveOperationException e) {
								RankedFsg.LOG.error("dev F3 check failed", e);
							}
						});
						if (left == 0 && Boolean.getBoolean("rankedfsg.autoreset.quit")) {
							// last step: Save and Quit like the pause menu, then check where we land
							client.execute(() -> {
								client.world.disconnect();
								client.disconnect(new net.minecraft.client.gui.screen.SaveLevelScreen(new net.minecraft.text.TranslatableText("menu.savingLevel")));
								client.openScreen(new TitleScreen());
							});
							Thread.sleep(15_000);
							RankedFsg.LOG.info("dev quit test: screen after Save and Quit = {}, in world = {}", client.currentScreen, client.player != null);
							devScreenshot(client, "rankedfsg-after-quit.png");
						} else if (isFilteredRun()) {
							// next seed from the pause menu's Ranked button, like a player would
							client.execute(() -> client.openScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true)));
							Thread.sleep(1500);
							devScreenshot(client, "rankedfsg-pause.png");
							Thread.sleep(500);
							client.execute(() -> ((RankedSeedButton) client.currentScreen.children().stream().filter(c -> c instanceof RankedSeedButton)
								.findFirst().orElseThrow(() -> new IllegalStateException("no Ranked button in the pause menu"))).onPress());
						} else {
							client.execute(Atum::scheduleReset);
						}
					}
				}
			} catch (InterruptedException ignored) {
			}
		}, "Ranked FSG dev auto-reset");
		t.setDaemon(true);
		t.start();
	}

	private static void devScreenshot(MinecraftClient client, String name) {
		client.execute(() -> net.minecraft.client.util.ScreenshotUtils.saveScreenshot(client.runDirectory, name,
			client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight(), client.getFramebuffer(), msg -> {}));
	}

	@Override
	public synchronized CompletableFuture<String> requestSeed() {
		if (!filtered) return atumDefault.requestSeed();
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
	public boolean shouldShowSeed() {
		return filtered ? SeedProvider.super.shouldShowSeed() : atumDefault.shouldShowSeed();
	}

	@Override
	public void onFail(Throwable t) {
		if (!filtered) {
			atumDefault.onFail(t);
			return;
		}
		RankedFsg.LOG.error("Ranked seed search failed", t);
	}

	@Override
	public Optional<AtumWaitingScreen> getWaitingScreen() {
		if (!filtered) return atumDefault.getWaitingScreen();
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
