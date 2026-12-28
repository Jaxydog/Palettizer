/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * Copyright © 2026 Jaxydog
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

package dev.jaxydog.palettizer.screen;

import dev.jaxydog.palettizer.PalettizerClient;
import dev.jaxydog.palettizer.screen.components.ColorEditBox;
import dev.jaxydog.palettizer.screen.components.ColorPreview;
import dev.jaxydog.palettizer.utility.ColorARGB;
import dev.jaxydog.palettizer.utility.ColorCache;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.common.util.Lazy;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import javax.annotation.Nullable;

@OnlyIn(Dist.CLIENT)
public final class PalettizerScreen extends Screen {

    public static final Lazy<PalettizerScreen> INSTANCE = Lazy.of(PalettizerScreen::new);

    private static final ResourceLocation TEXTURE = ResourceLocation
        .fromNamespaceAndPath(PalettizerClient.MOD_ID, "textures/gui/menu.png");

    private static final int SCREEN_WIDTH = 176;
    private static final int SCREEN_HEIGHT = 166;
    private static final int SCREEN_PADDING = 7;

    private static final int TITLE_TEXT_COLOR = 0xFF3F3F3F;
    private static final int TITLE_TEXT_X = PalettizerScreen.SCREEN_PADDING;
    private static final int TITLE_TEXT_Y = PalettizerScreen.SCREEN_PADDING - 1;

    private static final int PREVIEW_SIZE = 14;
    private static final int PREVIEW_X = PalettizerScreen.SCREEN_WIDTH - PalettizerScreen.PREVIEW_SIZE -
        PalettizerScreen.SCREEN_PADDING;
    private static final int PREVIEW_Y = PalettizerScreen.SCREEN_PADDING + 8;

    private static final int EDIT_BOX_X = PalettizerScreen.SCREEN_PADDING;
    private static final int EDIT_BOX_Y = PalettizerScreen.PREVIEW_Y;
    private static final int EDIT_BOX_WIDTH = PalettizerScreen.SCREEN_WIDTH - (PalettizerScreen.SCREEN_PADDING * 2) -
        PalettizerScreen.PREVIEW_SIZE - 2;
    private static final int EDIT_BOX_HEIGHT = PalettizerScreen.PREVIEW_SIZE;

    private static final int RESULTS_X = 8;
    private static final int RESULTS_Y = 33;
    private static final int RESULTS_ITEM_WIDTH = 16;
    private static final int RESULTS_ITEM_HEIGHT = 18;
    private static final int RESULTS_WIDTH = 144;
    private static final int RESULTS_HEIGHT = 126;
    private static final int RESULTS_PER_ROW = PalettizerScreen.RESULTS_WIDTH / PalettizerScreen.RESULTS_ITEM_WIDTH;
    private static final int RESULTS_PER_COLUMN = PalettizerScreen.RESULTS_HEIGHT /
        PalettizerScreen.RESULTS_ITEM_HEIGHT;
    private static final int RESULTS_PER_SCREEN = PalettizerScreen.RESULTS_PER_ROW *
        PalettizerScreen.RESULTS_PER_COLUMN;

    private static final int SCROLLER_X = 156;
    private static final int SCROLLER_Y = PalettizerScreen.RESULTS_Y - 1;
    private static final int SCROLLER_WIDTH = 12;
    private static final int SCROLLER_HEIGHT = 15;

    private int startX;
    private int startY;

    private boolean scrolling = false;
    private float scrollOffset = 0F;

    private ColorEditBox colorEditBox;
    private ColorPreview colorPreview;

    private @Nullable ColorARGB searchColor;
    private @Nullable List<ResourceLocation> searchResults;

    public PalettizerScreen() {
        this(Component.translatable("gui.palettizer.menu"));
    }

    public PalettizerScreen(final Component title) {
        super(title);
    }

    public boolean isScrollbarActive() {
        return Objects.nonNull(this.searchResults) && this.searchResults.size() > PalettizerScreen.RESULTS_PER_SCREEN;
    }

    public int getOffscreenResultRows() {
        return (this.searchResults.size() + PalettizerScreen.RESULTS_PER_ROW - 1) /
            PalettizerScreen.RESULTS_PER_ROW - PalettizerScreen.RESULTS_PER_COLUMN;
    }

    public int getResultsStartIndex() {
        return (int) ((this.scrollOffset * (float) this.getOffscreenResultRows()) + 0.5F) *
            PalettizerScreen.RESULTS_PER_ROW;
    }

    private OptionalInt getSelectedResultIndex(final int mouseX, final int mouseY) {
        if (Objects.isNull(this.searchResults)) return OptionalInt.empty();

        final int minX = this.startX + PalettizerScreen.RESULTS_X;
        final int minY = this.startY + PalettizerScreen.RESULTS_Y;
        final int maxX = minX + PalettizerScreen.RESULTS_WIDTH;
        final int maxY = minY + PalettizerScreen.RESULTS_HEIGHT;

        if (minX > mouseX || mouseX >= maxX || minY > mouseY || mouseY >= maxY) return OptionalInt.empty();

        final int gridX = ((int) mouseX - minX) / PalettizerScreen.RESULTS_ITEM_WIDTH;
        final int gridY = ((int) mouseY - minY) / PalettizerScreen.RESULTS_ITEM_HEIGHT;
        final int index = this.getResultsStartIndex() + (gridY * PalettizerScreen.RESULTS_PER_ROW) + gridX;

        if (index < this.searchResults.size()) {
            return OptionalInt.of(index);
        } else {
            return OptionalInt.empty();
        }
    }

    private Optional<ItemStack> getSelectedResultItem(final int mouseX, final int mouseY) {
        final OptionalInt index = this.getSelectedResultIndex(mouseX, mouseY);

        if (index.isEmpty()) return Optional.empty();

        final ResourceLocation location = this.searchResults.get(index.getAsInt());

        return Optional.of(BuiltInRegistries.BLOCK.get(location).asItem().getDefaultInstance());
    }

    @Override
    protected void init() {
        this.startX = (this.width - PalettizerScreen.SCREEN_WIDTH) / 2;
        this.startY = (this.height - PalettizerScreen.SCREEN_HEIGHT) / 2;

        final ColorEditBox colorEditBox = new ColorEditBox(
            this.font,
            this.startX + PalettizerScreen.EDIT_BOX_X,
            this.startY + PalettizerScreen.EDIT_BOX_Y,
            PalettizerScreen.EDIT_BOX_WIDTH,
            PalettizerScreen.EDIT_BOX_HEIGHT,
            this.colorEditBox,
            Component.empty()
        );
        final ColorPreview colorPreview = new ColorPreview(
            this.startX + PalettizerScreen.PREVIEW_X,
            this.startY + PalettizerScreen.PREVIEW_Y,
            PalettizerScreen.PREVIEW_SIZE,
            PalettizerScreen.PREVIEW_SIZE,
            Component.empty()
        );

        this.colorEditBox = this.addRenderableWidget(colorEditBox);
        this.colorPreview = this.addRenderableWidget(colorPreview);

        this.setInitialFocus(this.colorEditBox);
    }

    @Override
    public void tick() {
        super.tick();

        this.colorEditBox.getValueColor().ifPresent(color -> {
            if (Objects.nonNull(this.searchColor) && !this.searchColor.equals(color)) {
                this.searchResults = null;
                this.scrollOffset = 0F;
            }

            this.searchColor = color;
        });

        if (Objects.isNull(this.searchColor)) {
            this.colorPreview.clearPreviewColor();
            this.searchResults = null;
            this.scrollOffset = 0F;
        } else {
            this.colorPreview.setPreviewColor(this.searchColor.argb());

            if (Objects.isNull(this.searchResults)) {
                this.searchResults = ColorCache.INSTANCE.rank(this.searchColor);

                PalettizerClient.LOGGER.debug("Ranked {} blocks for color {}", searchResults.size(), this.searchColor);
            }
        }
    }

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        return this.mouseClickedOnScroller(mouseX, mouseY) ||
            this.mouseClickedOnResultItem(mouseX, mouseY) ||
            super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean mouseClickedOnScroller(final double mouseX, final double mouseY) {
        final int minX = this.startX + PalettizerScreen.SCROLLER_X;
        final int minY = this.startY + PalettizerScreen.SCROLLER_Y;
        final int maxX = minX + PalettizerScreen.SCROLLER_WIDTH;
        final int maxY = minY + PalettizerScreen.RESULTS_HEIGHT - 1;

        if (this.isScrollbarActive() && (minX <= mouseX && mouseX < maxX) && (minY <= mouseY && mouseY < maxY)) {
            this.scrolling = true;

            return true;
        } else {
            this.scrolling = false;

            return false;
        }
    }

    private boolean mouseClickedOnResultItem(final double mouseX, final double mouseY) {
        final Optional<ItemStack> itemStack = this.getSelectedResultItem((int) mouseX, (int) mouseY);

        if (itemStack.isEmpty()) return false;

        final Inventory playerInventory = this.getMinecraft().player.getInventory();
        final int playerInventoryIndex;

        if (playerInventory.player.getAbilities().instabuild) {
            playerInventory.setPickedItem(itemStack.get());

            final ItemStack selectedItem = playerInventory.player.getItemInHand(InteractionHand.MAIN_HAND);
            final int targetSlot = 36 + playerInventory.selected;

            this.getMinecraft().gameMode.handleCreativeModeItemAdd(selectedItem, targetSlot);
        } else if ((playerInventoryIndex = playerInventory.findSlotMatchingItem(itemStack.get())) != -1) {
            if (Inventory.isHotbarSlot(playerInventoryIndex)) {
                playerInventory.selected = playerInventoryIndex;
            } else {
                this.getMinecraft().gameMode.handlePickItem(playerInventoryIndex);
            }
        }

        this.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));

        return true;
    }

    @Override
    public boolean mouseDragged(
        final double mouseX,
        final double mouseY,
        final int button,
        final double dragX,
        final double dragY
    )
    {
        if (!this.isScrollbarActive() || !this.scrolling) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        final int minY = this.startY + PalettizerScreen.SCROLLER_Y;
        final int maxY = minY + PalettizerScreen.RESULTS_HEIGHT;

        final float height = (float) PalettizerScreen.SCROLLER_HEIGHT;
        final float heightHalf = height / 2F;

        this.scrollOffset = ((float) mouseY - (float) minY - heightHalf) / ((float) (maxY - minY) - height);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0F, 1F);

        return true;
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
        if (this.isScrollbarActive()) {
            final int i = this.getOffscreenResultRows();
            final float f = (float) scrollY / (float) i;

            this.scrollOffset = Mth.clamp(this.scrollOffset - f, 0F, 1F);
        }

        return true;
    }

    @Override
    public void render(final GuiGraphics guiGraphics, final int mouseX, final int mouseY, final float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        this.renderBase(guiGraphics);
        this.renderTitle(guiGraphics);

        this.renderables.forEach(renderable -> renderable.render(guiGraphics, mouseX, mouseY, partialTick));

        if (Objects.nonNull(this.searchResults)) {
            this.renderResults(guiGraphics, mouseX, mouseY);
        }

        this.renderScroller(guiGraphics);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    private void renderBase(final GuiGraphics guiGraphics) {
        final int x = this.startX;
        final int y = this.startY;
        final int w = PalettizerScreen.SCREEN_WIDTH;
        final int h = PalettizerScreen.SCREEN_HEIGHT;

        guiGraphics.blit(PalettizerScreen.TEXTURE, x, y, 0, 0, w, h);
    }

    private void renderTitle(final GuiGraphics guiGraphics) {
        final int x = this.startX + PalettizerScreen.TITLE_TEXT_X;
        final int y = this.startY + PalettizerScreen.TITLE_TEXT_Y;
        final int color = PalettizerScreen.TITLE_TEXT_COLOR;

        guiGraphics.drawString(this.font, this.getTitle(), x, y, color, false);
    }

    private void renderScroller(final GuiGraphics guiGraphics) {
        final int x = this.startX + PalettizerScreen.SCROLLER_X;
        final int y = this.startY + PalettizerScreen.SCROLLER_Y +
            (int) (this.scrollOffset * (PalettizerScreen.RESULTS_HEIGHT - PalettizerScreen.SCROLLER_HEIGHT));
        final int u = PalettizerScreen.SCREEN_WIDTH;
        final int v = this.isScrollbarActive() ? 0 : PalettizerScreen.SCROLLER_HEIGHT;
        final int w = PalettizerScreen.SCROLLER_WIDTH;
        final int h = PalettizerScreen.SCROLLER_HEIGHT;

        guiGraphics.blit(PalettizerScreen.TEXTURE, x, y, u, v, w, h);
    }

    private void renderResults(final GuiGraphics guiGraphics, final int mouseX, final int mouseY) {
        final int startX = this.startX + PalettizerScreen.RESULTS_X;
        final int startY = this.startY + PalettizerScreen.RESULTS_Y;
        final int startIndex = this.getResultsStartIndex();
        final int endIndex = Math.min(startIndex + PalettizerScreen.RESULTS_PER_SCREEN, this.searchResults.size());
        final OptionalInt selectedIndex = this.getSelectedResultIndex(mouseX, mouseY);

        for (int index = startIndex; index < endIndex; index += 1) {
            final ResourceLocation location = this.searchResults.get(index);
            final ItemStack stack = BuiltInRegistries.BLOCK.get(location).asItem().getDefaultInstance();

            final int rowIndex = index - startIndex;
            final int x = startX + (PalettizerScreen.RESULTS_ITEM_WIDTH *
                (rowIndex % PalettizerScreen.RESULTS_PER_ROW));
            final int y = startY + (PalettizerScreen.RESULTS_ITEM_HEIGHT *
                (rowIndex / PalettizerScreen.RESULTS_PER_ROW));

            final int w = PalettizerScreen.RESULTS_ITEM_WIDTH;
            final int h = PalettizerScreen.RESULTS_ITEM_HEIGHT;
            final int u = PalettizerScreen.SCREEN_WIDTH + PalettizerScreen.SCROLLER_WIDTH;
            final int v;

            if (selectedIndex.isPresent() && selectedIndex.getAsInt() == index) {
                v = PalettizerScreen.RESULTS_ITEM_HEIGHT;
            } else {
                v = 0;
            }

            guiGraphics.blit(PalettizerScreen.TEXTURE, x, y - 1, u, v, w, h);
            guiGraphics.renderItem(stack, x, y);
        }
    }

    private void renderTooltip(final GuiGraphics guiGraphics, final int mouseX, final int mouseY) {
        final Optional<ItemStack> itemStack = this.getSelectedResultItem(mouseX, mouseY);

        if (itemStack.isEmpty()) return;

        guiGraphics.renderTooltip(this.font, itemStack.get(), mouseX, mouseY);
    }

}
