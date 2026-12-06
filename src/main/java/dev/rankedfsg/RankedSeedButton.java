package dev.rankedfsg;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;

/** Button styled like Atum's (an item icon on a 20x20 button): right of Singleplayer it starts a Ranked-seed run, in the pause menu it resets to the next Ranked seed. */
public final class RankedSeedButton extends ButtonWidget {
	private static final Identifier ICON = new Identifier("textures/item/diamond_boots.png");
	private final TextRenderer textRenderer;

	public RankedSeedButton(int x, int y, TextRenderer textRenderer) {
		super(x, y, 20, 20, LiteralText.EMPTY, b -> AtumSeedProvider.startFilteredRun());
		this.textRenderer = textRenderer;
	}

	@Override
	public void renderButton(MatrixStack matrices, int mouseX, int mouseY, float delta) {
		super.renderButton(matrices, mouseX, mouseY, delta);
		MinecraftClient.getInstance().getTextureManager().bindTexture(ICON);
		drawTexture(matrices, this.x + 2, this.y + 2, 0, 0, 16, 16, 16, 16);
		if (this.isHovered()) {
			drawCenteredText(matrices, this.textRenderer, new LiteralText("Ranked seed"), this.x + this.width / 2, this.y - 15, 0xFFFFFF);
		}
	}
}
