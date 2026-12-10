package dev.livingadventurers.client;

import dev.livingadventurers.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** A small leather label with gold lettering, in keeping with the journal. */
final class InkButton extends Button {
    InkButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hover = active && isHoveredOrFocused();
        int base = !active ? 0xFF8C7650 : hover ? 0xFF7A5230 : 0xFF553620;
        graphics.fill(getX(), getY(), getX() + width, getY() + height, 0xFF2B1D10);
        graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, base);
        graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + 2, 0x33FFFFFF);
        graphics.fill(getX() + 1, getY() + height - 2, getX() + width - 1, getY() + height - 1, 0x33000000);
        graphics.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2,
                getY() + (height - 8) / 2, active ? 0xFFF1D28A : 0xFFCDBB95);
    }

    @Override
    public void playDownSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(ModRegistry.JOURNAL_STAMP.get(), 1.0F, 0.9F));
    }
}
