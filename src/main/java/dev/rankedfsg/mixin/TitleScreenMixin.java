package dev.rankedfsg.mixin;

import dev.rankedfsg.AtumSeedProvider;
import dev.rankedfsg.RankedSeedButton;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the Ranked seed button to the right of Singleplayer, mirroring Atum's button on the left. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	protected TitleScreenMixin(Text title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void rankedfsg$addRankedButton(CallbackInfo ci) {
		if (!FabricLoader.getInstance().isModLoaded("atum")) return; // the button starts an Atum run
		AtumSeedProvider.onTitleScreen();
		this.addButton(new RankedSeedButton(this.width / 2 + 104, this.height / 4 + 48, this.textRenderer));
	}
}
