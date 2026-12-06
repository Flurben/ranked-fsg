package dev.rankedfsg.mixin;

import dev.rankedfsg.AtumSeedProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Save and Quit from a Ranked run lands on the title screen instead of Atum starting another world. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Inject(method = "openScreen", at = @At("HEAD"))
	private void rankedfsg$quitEndsRankedRun(Screen screen, CallbackInfo ci) {
		// runs before TitleScreen.init, where Atum schedules the next reset
		if (screen instanceof TitleScreen && FabricLoader.getInstance().isModLoaded("atum")) AtumSeedProvider.beforeTitleScreen();
	}
}
