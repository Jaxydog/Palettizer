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
import net.minecraft.client.gui.navigation.ScreenAxis;
import net.minecraft.client.gui.navigation.ScreenRectangle;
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
    private static final int TITLE_TEXT_X = SCREEN_PADDING;
    private static final int TITLE_TEXT_Y = SCREEN_PADDING - 1;

    private static final int PREVIEW_SIZE = 14;
    private static final int PREVIEW_X = SCREEN_WIDTH - PREVIEW_SIZE - SCREEN_PADDING;
    private static final int PREVIEW_Y = SCREEN_PADDING + 8;

    private static final int EDIT_BOX_X = SCREEN_PADDING;
    private static final int EDIT_BOX_Y = PREVIEW_Y;
    private static final int EDIT_BOX_WIDTH = SCREEN_WIDTH - (SCREEN_PADDING * 2) - PREVIEW_SIZE - 2;
    private static final int EDIT_BOX_HEIGHT = PREVIEW_SIZE;

    private static final int RESULTS_X = 8;
    private static final int RESULTS_Y = 33;
    private static final int RESULTS_ITEM_WIDTH = 16;
    private static final int RESULTS_ITEM_HEIGHT = 18;
    private static final int RESULTS_WIDTH = 144;
    private static final int RESULTS_HEIGHT = 126;
    private static final int RESULTS_PER_ROW = RESULTS_WIDTH / RESULTS_ITEM_WIDTH;
    private static final int RESULTS_PER_COLUMN = RESULTS_HEIGHT / RESULTS_ITEM_HEIGHT;
    private static final int RESULTS_PER_SCREEN = RESULTS_PER_ROW * RESULTS_PER_COLUMN;

    private static final int SCROLLER_X = 156;
    private static final int SCROLLER_Y = RESULTS_Y - 1;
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

    private ScreenRectangle getRectangle(final int x, final int y, final int w, final int h) {
        return ScreenRectangle.of(ScreenAxis.HORIZONTAL, this.startX + x, this.startY + y, w, h);
    }

    private ScreenRectangle getScreenRectangle() {
        return this.getRectangle(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
    }

    private ScreenRectangle getPreviewRectangle() {
        return this.getRectangle(PREVIEW_X, PREVIEW_Y, PREVIEW_SIZE, PREVIEW_SIZE);
    }

    private ScreenRectangle getEditBoxRectangle() {
        return this.getRectangle(EDIT_BOX_X, EDIT_BOX_Y, EDIT_BOX_WIDTH, EDIT_BOX_HEIGHT);
    }

    private ScreenRectangle getResultsRectangle() {
        return this.getRectangle(RESULTS_X, RESULTS_Y, RESULTS_WIDTH, RESULTS_HEIGHT);
    }

    private ScreenRectangle getResultRectangle(final int index) {
        final int x = RESULTS_X + (RESULTS_ITEM_WIDTH * (index % RESULTS_PER_ROW));
        final int y = RESULTS_Y + (RESULTS_ITEM_HEIGHT * (index / RESULTS_PER_ROW));

        return this.getRectangle(x, y, RESULTS_ITEM_WIDTH, RESULTS_ITEM_HEIGHT);
    }

    private ScreenRectangle getScrollbarRectangle() {
        return this.getRectangle(SCROLLER_X, SCROLLER_Y, SCROLLER_WIDTH, RESULTS_HEIGHT - 1);
    }

    private ScreenRectangle getScrollerRectangle() {
        final int offset = (int) (this.scrollOffset * (RESULTS_HEIGHT - SCROLLER_HEIGHT));

        return this.getRectangle(SCROLLER_X, SCROLLER_Y + offset, SCROLLER_WIDTH, SCROLLER_HEIGHT);
    }

    public boolean isScrollbarActive() {
        return Objects.nonNull(this.searchResults) && this.searchResults.size() > RESULTS_PER_SCREEN;
    }

    public int getOffscreenResultRows() {
        return (this.searchResults.size() + RESULTS_PER_ROW - 1) / RESULTS_PER_ROW - RESULTS_PER_COLUMN;
    }

    public int getResultsStartIndex() {
        return (int) ((this.scrollOffset * (float) this.getOffscreenResultRows()) + 0.5F) * RESULTS_PER_ROW;
    }

    private OptionalInt getSelectedResultIndex(final int mouseX, final int mouseY) {
        if (Objects.isNull(this.searchResults)) return OptionalInt.empty();

        final ScreenRectangle rect = this.getResultsRectangle();

        if (!rect.containsPoint(mouseX, mouseY)) return OptionalInt.empty();

        final int gridX = ((int) mouseX - rect.left()) / RESULTS_ITEM_WIDTH;
        final int gridY = ((int) mouseY - rect.top()) / RESULTS_ITEM_HEIGHT;
        final int index = this.getResultsStartIndex() + (gridY * RESULTS_PER_ROW) + gridX;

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
        this.startX = (this.width - SCREEN_WIDTH) / 2;
        this.startY = (this.height - SCREEN_HEIGHT) / 2;

        this.colorEditBox = this
            .addRenderableWidget(new ColorEditBox(this.font, this.getEditBoxRectangle(), this.colorEditBox));
        this.colorPreview = this.addRenderableWidget(new ColorPreview(this.getPreviewRectangle(), this.colorPreview));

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
        return this.mouseClickedOnScrollbar(mouseX, mouseY) || this.mouseClickedOnResultItem(mouseX, mouseY)
            || super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean mouseClickedOnScrollbar(final double mouseX, final double mouseY) {
        final ScreenRectangle rect = this.getScrollbarRectangle();

        if (this.isScrollbarActive() && rect.containsPoint((int) mouseX, (int) mouseY)) {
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
        final boolean blockPicked;

        if (playerInventory.player.getAbilities().instabuild) {
            playerInventory.setPickedItem(itemStack.get());

            final ItemStack selectedItem = playerInventory.player.getItemInHand(InteractionHand.MAIN_HAND);
            final int targetSlot = 36 + playerInventory.selected;

            this.getMinecraft().gameMode.handleCreativeModeItemAdd(selectedItem, targetSlot);

            blockPicked = true;
        } else if ((playerInventoryIndex = playerInventory.findSlotMatchingItem(itemStack.get())) != -1) {
            if (Inventory.isHotbarSlot(playerInventoryIndex)) {
                playerInventory.selected = playerInventoryIndex;
            } else {
                this.getMinecraft().gameMode.handlePickItem(playerInventoryIndex);
            }

            blockPicked = true;
        } else {
            blockPicked = false;
        }

        if (blockPicked) {
            this.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        }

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

        final ScreenRectangle rect = this.getScrollbarRectangle();
        final float height = (float) SCROLLER_HEIGHT;
        final float heightHalf = height / 2F;

        this.scrollOffset = ((float) mouseY - (float) rect.top() - heightHalf) / ((float) rect.height() - height);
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
        final ScreenRectangle rect = this.getScreenRectangle();

        guiGraphics.blit(TEXTURE, rect.left(), rect.top(), 0, 0, rect.width(), rect.height());
    }

    private void renderTitle(final GuiGraphics guiGraphics) {
        final int x = this.startX + TITLE_TEXT_X;
        final int y = this.startY + TITLE_TEXT_Y;

        guiGraphics.drawString(this.font, this.getTitle(), x, y, TITLE_TEXT_COLOR, false);
    }

    private void renderScroller(final GuiGraphics guiGraphics) {
        final ScreenRectangle rect = this.getScrollerRectangle();

        final int index = this.isScrollbarActive() ? 0 : SCROLLER_HEIGHT;

        guiGraphics.blit(TEXTURE, rect.left(), rect.top(), SCREEN_WIDTH, index, rect.width(), rect.height());
    }

    private void renderResults(final GuiGraphics guiGraphics, final int mouseX, final int mouseY) {
        final int startIndex = this.getResultsStartIndex();
        final int endIndex = Math.min(startIndex + RESULTS_PER_SCREEN, this.searchResults.size());
        final OptionalInt selectedIndex = this.getSelectedResultIndex(mouseX, mouseY);
        final Inventory inventory = this.getMinecraft().player.getInventory();
        final boolean bypassInventoryCheck = inventory.player.getAbilities().instabuild;

        for (int index = startIndex; index < endIndex; index += 1) {
            final ResourceLocation location = this.searchResults.get(index);
            final ItemStack stack = BuiltInRegistries.BLOCK.get(location).asItem().getDefaultInstance();
            final boolean canPickItem = bypassInventoryCheck || inventory.findSlotMatchingItem(stack) != -1;

            final ScreenRectangle rect = this.getResultRectangle(index - startIndex);
            final int u = SCREEN_WIDTH + SCROLLER_WIDTH;
            final int v;

            if (!canPickItem) {
                v = RESULTS_ITEM_HEIGHT * 2;
            } else if (selectedIndex.isPresent() && selectedIndex.getAsInt() == index) {
                v = RESULTS_ITEM_HEIGHT;
            } else {
                v = 0;
            }

            guiGraphics.blit(TEXTURE, rect.left(), rect.top() - 1, u, v, rect.width(), rect.height());
            guiGraphics.renderItem(stack, rect.left(), rect.top());
        }
    }

    private void renderTooltip(final GuiGraphics guiGraphics, final int mouseX, final int mouseY) {
        final Optional<ItemStack> itemStack = this.getSelectedResultItem(mouseX, mouseY);

        if (itemStack.isEmpty()) return;

        guiGraphics.renderTooltip(this.font, itemStack.get(), mouseX, mouseY);
    }

}
