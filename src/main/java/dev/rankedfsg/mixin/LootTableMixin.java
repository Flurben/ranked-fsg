package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.context.LootContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** Ranked's modified loot: overworld ruined portal chests get an extra pool of 18-24 iron nuggets. */
@Mixin(LootTable.class)
public abstract class LootTableMixin {
	@Inject(method = "generateUnprocessedLoot", at = @At("TAIL"))
	private void rankedfsg$ruinedPortalIron(LootContext context, Consumer<ItemStack> consumer, CallbackInfo ci) {
		ServerWorld world = context.getWorld();
		if (world.getRegistryKey() != World.OVERWORLD || !Ranked.filtered(world)) return;
		if (world.getServer().getLootManager().getTable(LootTables.RUINED_PORTAL_CHEST) != (Object) this) return;
		consumer.accept(new ItemStack(Items.IRON_NUGGET, 18 + context.getRandom().nextInt(7)));
	}
}
