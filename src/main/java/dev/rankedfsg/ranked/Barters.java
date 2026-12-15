package dev.rankedfsg.ranked;

import dev.rankedfsg.mixin.PiglinBrainInvoker;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Ranked's "Modified Piglin Barters" (on by default): in every block of 72 barters, 3 shuffled slots are pearl trades
 * and 6 obsidian trades. A natural pearl or obsidian roll uses up a slot of its kind (a pearl with none left is
 * rerolled); reaching a slot that wasn't used up gives 4-8 pearls or 1 obsidian instead of the rolled item.
 */
public final class Barters {
	private Barters() {}

	public static ItemStack guarantee(PiglinEntity piglin, ItemStack rolled, Random random) {
		RankedWorld s = RankedWorld.of(piglin.getServer().getOverworld());
		ItemStack result = pick(s, piglin, rolled, random);
		if (!s.rerolling) s.barters++;
		return result;
	}

	private static ItemStack pick(RankedWorld s, PiglinEntity piglin, ItemStack rolled, Random random) {
		if (s.barters >= 72) {
			s.barters = 0;
			List<Integer> order = new ArrayList<>();
			for (int i = 0; i < 72; i++) order.add(i);
			Collections.shuffle(order, random);
			for (int i = 0; i < 3; i++) s.pearlSlots.add(order.remove(0));
			for (int i = 0; i < 6; i++) s.obsidianSlots.add(order.remove(0));
		}
		if (rolled.getItem() == Items.ENDER_PEARL) {
			if (s.pearlSlots.isEmpty()) {
				s.rerolling = true;
				List<ItemStack> again = PiglinBrainInvoker.rankedfsg$getBarteredItem(piglin); // goes through this guarantee again
				s.rerolling = false;
				return again.get(0);
			}
			s.pearlSlots.remove(0);
			return rolled;
		}
		if (rolled.getItem() == Items.OBSIDIAN) {
			if (!s.obsidianSlots.isEmpty()) s.obsidianSlots.remove(0);
			return rolled;
		}
		int pearl = s.pearlSlots.indexOf(s.barters);
		if (pearl != -1) {
			if (!s.rerolling) s.pearlSlots.remove(pearl);
			return new ItemStack(Items.ENDER_PEARL, random.nextInt(5) + 4);
		}
		int obsidian = s.obsidianSlots.indexOf(s.barters);
		if (obsidian != -1) {
			if (!s.rerolling) s.obsidianSlots.remove(obsidian);
			return new ItemStack(Items.OBSIDIAN);
		}
		return rolled;
	}
}
