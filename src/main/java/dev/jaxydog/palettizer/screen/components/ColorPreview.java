/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * Copyright © 2026–2027 Jaxydog
 *
 * This file is part of Palettizer.
 *
 * Palettizer is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General
 * Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 *
 * Palettizer is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Affero General Public License along with Palettizer. If not, see
 * <https://www.gnu.org/licenses/>.
 */

package dev.jaxydog.palettizer.screen.components;

import java.util.Objects;

import javax.annotation.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ColorPreview extends AbstractWidget {

    private static final int BORDER_COLOR = 0xFFA0A0A0;
    private static final int BORDER_WIDTH = 1;

    private static final int CHECKERBOARD_SIZE = 2;
    private static final int CHECKERBOARD_LIGHT_COLOR = 0xFFFFFFFF;
    private static final int CHECKERBOARD_DARK_COLOR = 0xFFBBBBBB;

    private static final int EMPTY_COLOR = 0x00000000;

    private int previewColor = ColorPreview.EMPTY_COLOR;

    public ColorPreview(final ScreenRectangle rect, final @Nullable ColorPreview colorPreview) {
        super(rect.left(), rect.top(), rect.width(), rect.height(), Component.empty());

        if (Objects.nonNull(colorPreview)) {
            this.setPreviewColor(colorPreview.getPreviewColor());
        }
    }

    public int getPreviewColor() {
        return this.previewColor;
    }

    public void setPreviewColor(final int color) {
        this.previewColor = color;
    }

    public void clearPreviewColor() {
        this.previewColor = ColorPreview.EMPTY_COLOR;
    }

    @Override
    public void playDownSound(SoundManager handler) {

    }

    @Override
    protected void renderWidget(
        final GuiGraphics guiGraphics,
        final int mouseX,
        final int mouseY,
        final float partialTick
    )
    {
        if (!this.visible) return;

        this.renderWidgetBackground(guiGraphics);

        // Only render the checkerboard if the color has transparency.
        if ((this.getPreviewColor() & 0xFF000000) != 0xFF000000) {
            this.renderWidgetBackgroundCheckerboard(guiGraphics);
        }

        this.renderWidgetPreviewColor(guiGraphics);
    }

    protected void renderWidgetBackground(final GuiGraphics guiGraphics) {
        final int minX = this.getX();
        final int minY = this.getY();
        final int maxX = minX + this.getWidth();
        final int maxY = minY + this.getHeight();

        guiGraphics.fill(RenderType.gui(), minX, minY, maxX, maxY, ColorPreview.BORDER_COLOR);
    }

    protected void renderWidgetBackgroundCheckerboard(final GuiGraphics guiGraphics) {
        final int minX = this.getX() + BORDER_WIDTH;
        final int minY = this.getY() + BORDER_WIDTH;
        final int maxX = minX + this.getWidth() - (BORDER_WIDTH * 2);
        final int maxY = minY + this.getHeight() - (BORDER_WIDTH * 2);

        final int squaresPerRow = this.getWidth() / CHECKERBOARD_SIZE;
        final int squaresPerColumn = this.getHeight() / CHECKERBOARD_SIZE;

        for (int column = 0; column < squaresPerColumn; column += 1) {
            for (int row = 0; row < squaresPerRow; row += 1) {
                final int squareX = row * CHECKERBOARD_SIZE;
                final int squareY = column * CHECKERBOARD_SIZE;

                final int squareMinX = Math.max(minX, this.getX() + squareX);
                final int squareMinY = Math.max(minY, this.getY() + squareY);
                final int squareMaxX = Math.min(maxX, this.getX() + squareX + CHECKERBOARD_SIZE);
                final int squareMaxY = Math.min(maxY, this.getY() + squareY + CHECKERBOARD_SIZE);

                final int color = row % 2 == column % 2 ? CHECKERBOARD_LIGHT_COLOR : CHECKERBOARD_DARK_COLOR;

                guiGraphics.fill(RenderType.gui(), squareMinX, squareMinY, squareMaxX, squareMaxY, color);
            }
        }
    }

    protected void renderWidgetPreviewColor(final GuiGraphics guiGraphics) {
        final int minX = this.getX() + BORDER_WIDTH;
        final int minY = this.getY() + BORDER_WIDTH;
        final int maxX = minX + this.getWidth() - (BORDER_WIDTH * 2);
        final int maxY = minY + this.getHeight() - (BORDER_WIDTH * 2);

        guiGraphics.fill(RenderType.guiOverlay(), minX, minY, maxX, maxY, this.getPreviewColor());
    }

    @Override
    protected void updateWidgetNarration(final NarrationElementOutput narrationElementOutput) {

    }

}
