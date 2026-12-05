package dev.rankedfsg.filter;

import com.seedfinding.mccore.util.pos.CPos;

/** {@code ./gradlew benchFilter -Pcount=N}: finds N seeds, re-verifies each from scratch, prints timings. */
public final class FilterBench {
	public static void main(String[] args) throws Exception {
		if (args.length == 4 && args[0].equals("ravines")) {
			RankedFilter.printMagmaRavines(Long.parseLong(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]));
			return;
		}
		if (args.length == 4) { // loot <seed> <chunkX> <chunkZ>: print simulated ruined portal chests, for in-game comparison
			RankedFilter.printRuinedPortalLoot(Long.parseLong(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]));
			return;
		}
		int count = args.length > 0 ? Integer.parseInt(args[0]) : 10;
		checkStateRandom();
		int threads = SeedSearch.defaultThreads();
		System.out.println("threads=" + threads);
		long total = 0;
		for (int i = 0; i < count; i++) {
			long t0 = System.nanoTime();
			RankedFilter.Result r = SeedSearch.start(threads).get();
			long ms = (System.nanoTime() - t0) / 1_000_000;
			total += ms;
			verify(r);
			System.out.println(ms + " ms  " + r);
		}
		System.out.println("average " + total / count + " ms per found seed");
		long ss = RankedFilter.STRUCTURE_SEEDS.sum(), full = RankedFilter.FULL_SEEDS.sum();
		System.out.printf("checked %,d structure seeds (%,.0f/s) and %,d full seeds (%,.0f/s) across %d threads%n",
			ss, ss * 1000.0 / total, full, full * 1000.0 / total, threads);
	}

	/** Independent re-check of the 48-bit nether layout and distance rules on a fresh filter instance. */
	private static void verify(RankedFilter.Result r) {
		RankedFilter f = new RankedFilter();
		long ss = r.seed & ((1L << 48) - 1);
		CPos[] nether = f.netherLayout(r.netherSeed & ((1L << 48) - 1));
		check(nether != null && nether[0].equals(r.bastion) && nether[1].equals(r.fortress), "nether layout", r);
		check(Math.hypot(r.bastion.getX(), r.bastion.getZ()) <= 14, "bastion within 14 chunks", r);
		check(Math.hypot(r.fortress.getX() - r.bastion.getX(), r.fortress.getZ() - r.bastion.getZ()) <= 16, "fortress near bastion", r);
		check(f.overworldCandidates(ss, r.type).contains(r.overworldStructure), "overworld candidate", r);
	}

	/** The saveable RNG must produce exactly java.util.Random's sequence. */
	private static void checkStateRandom() {
		java.util.Random a = new java.util.Random(-123456789L);
		java.util.Random b = new dev.rankedfsg.RankedRng.StateRandom(-123456789L);
		for (int i = 0; i < 1000; i++) {
			if (a.nextInt(72) != b.nextInt(72) || a.nextDouble() != b.nextDouble() || a.nextLong() != b.nextLong()) {
				throw new AssertionError("StateRandom diverged from java.util.Random at draw " + i);
			}
		}
		System.out.println("StateRandom matches java.util.Random");
	}

	private static void check(boolean ok, String what, RankedFilter.Result r) {
		if (!ok) throw new AssertionError(what + " failed for " + r);
	}
}
