package dev.rankedfsg.filter;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/** Runs {@link RankedFilter} on several daemon threads; the first thread to find a seed completes the future. */
public final class SeedSearch {
	private SeedSearch() {}

	public static int defaultThreads() {
		return Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
	}

	public static CompletableFuture<RankedFilter.Result> start(int threads) {
		String forced = System.getProperty("rankedfsg.type"); // dev testing only: one start type, e.g. VILLAGE
		RankedFilter.OverworldType type = forced != null ? RankedFilter.OverworldType.valueOf(forced) : RankedFilter.pickType(ThreadLocalRandom.current());
		return start(threads, type, null, true, true);
	}

	/** Searches a new overworld and/or Nether half, keeping the rest of {@code keep} (same seed type). */
	public static CompletableFuture<RankedFilter.Result> reroll(int threads, RankedFilter.Result keep, boolean overworld, boolean nether) {
		return start(threads, keep.type, keep, overworld, nether);
	}

	private static CompletableFuture<RankedFilter.Result> start(int threads, RankedFilter.OverworldType type,
			RankedFilter.Result keep, boolean newOverworld, boolean newNether) {
		CompletableFuture<RankedFilter.Result> future = new CompletableFuture<>();
		for (int i = 0; i < threads; i++) {
			Thread t = new Thread(() -> {
				try {
					RankedFilter.Result r = new RankedFilter().find(type, new Random(ThreadLocalRandom.current().nextLong()),
						future::isDone, keep, newOverworld, newNether);
					if (r != null) future.complete(r);
				} catch (Throwable e) {
					future.completeExceptionally(e);
				}
			}, "RankedFSG-search-" + i);
			t.setDaemon(true);
			t.setPriority(Thread.MIN_PRIORITY);
			t.start();
		}
		return future;
	}
}
