package dev.rankedfsg.mixin;

import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LootableContainerBlockEntity.class)
public interface LootableContainerBlockEntityAccessor {
	@Accessor("lootTableId")
	Identifier rankedfsg$getLootTableId();

	@Accessor("lootTableSeed")
	long rankedfsg$getLootTableSeed();
}
