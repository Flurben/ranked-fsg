package dev.rankedfsg.mixin;

import dev.rankedfsg.AtumSeedProvider;
import dev.rankedfsg.RankedSeedButton;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** During a Ranked run, puts the Ranked seed button right of Save and Quit to Title: resets to the next filtered seed. */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
	protected GameMenuScreenMixin(Text title) {
		super(title);
	}

	@Inject(method = "initWidgets", at = @At("TAIL"))
	private void rankedfsg$addRankedButton(CallbackInfo ci) {
		if (!FabricLoader.getInstance().isModLoaded("atum") || !AtumSeedProvider.isFilteredRun()) return;
		this.addButton(new RankedSeedButton(this.width / 2 + 106, this.height / 4 + 104, this.textRenderer));
	}
}
