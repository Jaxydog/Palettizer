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
        final int offset = (int) (this.getScrollOffset() * (RESULTS_HEIGHT - SCROLLER_HEIGHT));

        return this.getRectangle(SCROLLER_X, SCROLLER_Y + offset, SCROLLER_WIDTH, SCROLLER_HEIGHT);
    }

    public boolean hasSearchColor() {
        return Objects.nonNull(this.searchColor);
    }

    public void clearSearchColor() {
        this.searchColor = null;
    }

    public void setSearchColor(final ColorARGB color) {
        this.searchColor = color;
    }

    public ColorARGB getSearchColor() {
        return this.hasSearchColor() ? this.searchColor : new ColorARGB(0);
    }

    public boolean hasSearchResults() {
        return Objects.nonNull(this.searchResults);
    }

    public void clearSearchResults() {
        this.searchResults = null;
    }

    public void rankSearchResults() {
        this.searchResults = ColorCache.INSTANCE.rank(this.getSearchColor());

        PalettizerClient.LOGGER.info("Found {} blocks for color {}", searchResults.size(), this.searchColor);
    }

    public List<ResourceLocation> getSearchResults() {
        return this.hasSearchResults() ? List.copyOf(this.searchResults) : List.of();
    }

    public boolean isScrollbarEnabled() {
        return this.getSearchResults().size() > RESULTS_PER_SCREEN;
    }

    public boolean isScrolling() {
        return this.scrolling;
    }

    public void setScrolling(final boolean scrolling) {
        this.scrolling = scrolling;
    }

    public float getScrollOffset() {
        return this.scrollOffset;
    }

    public void setScrollOffset(final float offset) {
        this.scrollOffset = Mth.clamp(offset, 0F, 1F);
    }

    public int getOffscreenResultRows() {
        return (this.getSearchResults().size() + RESULTS_PER_ROW - 1) / RESULTS_PER_ROW - RESULTS_PER_COLUMN;
    }

    public int getResultsStartIndex() {
        return (int) ((this.getScrollOffset() * (float) this.getOffscreenResultRows()) + 0.5F) * RESULTS_PER_ROW;
    }

    private OptionalInt getSelectedResultIndex(final int mouseX, final int mouseY) {
        if (!this.hasSearchResults()) return OptionalInt.empty();

        final ScreenRectangle rect = this.getResultsRectangle();

        if (!rect.containsPoint(mouseX, mouseY)) return OptionalInt.empty();

        final int gridX = ((int) mouseX - rect.left()) / RESULTS_ITEM_WIDTH;
        final int gridY = ((int) mouseY - rect.top()) / RESULTS_ITEM_HEIGHT;
        final int index = this.getResultsStartIndex() + (gridY * RESULTS_PER_ROW) + gridX;

        if (index < this.getSearchResults().size()) {
            return OptionalInt.of(index);
        } else {
            return OptionalInt.empty();
        }
    }

    private Optional<ItemStack> getSelectedResultItem(final int mouseX, final int mouseY) {
        final OptionalInt index = this.getSelectedResultIndex(mouseX, mouseY);

        if (index.isEmpty()) return Optional.empty();

        final ResourceLocation location = this.getSearchResults().get(index.getAsInt());

        return Optional.of(BuiltInRegistries.BLOCK.get(location).asItem().getDefaultInstance());
    }

    private void playClickSound() {
        this.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
    }

    @Override
    protected void init() {
        this.startX = (this.width - SCREEN_WIDTH) / 2;
        this.startY = (this.height - SCREEN_HEIGHT) / 2;

        this.colorEditBox = this
            .addRenderableWidget(new ColorEditBox(this.font, this.getEditBoxRectangle(), this.colorEditBox));
        this.colorPreview = this.addRenderableWidget(new ColorPreview(this.getPreviewRectangle(), this.colorPreview));

        this.setInitialFocus(this.colorEditBox);

        PalettizerClient.LOGGER.debug("Initialized GUI");
    }

    @Override
    public void tick() {
        super.tick();

        this.colorEditBox.getValueColor().ifPresent(color -> {
            if (!this.hasSearchColor() || !this.getSearchColor().equals(color)) {
                this.clearSearchResults();
                this.setScrollOffset(0F);

                PalettizerClient.LOGGER.debug("Searching for new color {}", color);
            }

            this.setSearchColor(color);
        });

        if (!this.hasSearchColor()) {
            this.colorPreview.clearPreviewColor();

            this.clearSearchResults();
            this.setScrollOffset(0F);
        } else {
            this.colorPreview.setPreviewColor(this.getSearchColor().argb());

            if (!this.hasSearchResults()) {
                this.rankSearchResults();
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

        if (this.isScrollbarEnabled() && rect.containsPoint((int) mouseX, (int) mouseY)) {
            this.setScrolling(true);
        } else {
            this.setScrolling(false);
        }

        return this.isScrolling();
    }

    private boolean mouseClickedOnResultItem(final double mouseX, final double mouseY) {
        final Optional<ItemStack> resultStack = this.getSelectedResultItem((int) mouseX, (int) mouseY);

        if (resultStack.isEmpty()) return false;

        final Inventory inventory = this.getMinecraft().player.getInventory();
        final int containedSlot;

        if (inventory.player.getAbilities().instabuild) {
            inventory.setPickedItem(resultStack.get());

            final ItemStack heldStack = inventory.player.getItemInHand(InteractionHand.MAIN_HAND);

            this.getMinecraft().gameMode.handleCreativeModeItemAdd(heldStack, inventory.selected + 36);
            this.playClickSound();

            PalettizerClient.LOGGER.debug("Creative-mode picked item {}", resultStack.get().getItem());

            return true;
        } else if ((containedSlot = inventory.findSlotMatchingItem(resultStack.get())) != -1) {
            if (Inventory.isHotbarSlot(containedSlot)) {
                inventory.selected = containedSlot;
            } else {
                this.getMinecraft().gameMode.handlePickItem(containedSlot);
            }

            this.playClickSound();

            PalettizerClient.LOGGER.debug("Survival-mode picked item {}", resultStack.get().getItem());

            return true;
        }

        return false;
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
        if (!this.isScrollbarEnabled() || !this.isScrolling()) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        final ScreenRectangle rect = this.getScrollbarRectangle();
        final float height = (float) SCROLLER_HEIGHT;
        final float heightHalf = height / 2F;

        this.setScrollOffset(((float) mouseY - (float) rect.top() - heightHalf) / ((float) rect.height() - height));

        return true;
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
        if (this.isScrollbarEnabled()) {
            final int i = this.getOffscreenResultRows();

            this.setScrollOffset(this.getScrollOffset() - ((float) scrollY / (float) i));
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

        final int index = this.isScrollbarEnabled() ? 0 : SCROLLER_HEIGHT;

        guiGraphics.blit(TEXTURE, rect.left(), rect.top(), SCREEN_WIDTH, index, rect.width(), rect.height());
    }

    private void renderResults(final GuiGraphics guiGraphics, final int mouseX, final int mouseY) {
        final List<ResourceLocation> results = this.getSearchResults();

        final int startIndex = this.getResultsStartIndex();
        final int endIndex = Math.min(startIndex + RESULTS_PER_SCREEN, results.size());
        final OptionalInt selectedIndex = this.getSelectedResultIndex(mouseX, mouseY);

        final Inventory inventory = this.getMinecraft().player.getInventory();
        final boolean bypassInventoryCheck = inventory.player.getAbilities().instabuild;

        for (int index = startIndex; index < endIndex; index += 1) {
            final ItemStack resultStack = BuiltInRegistries.BLOCK.get(results.get(index)).asItem().getDefaultInstance();
            final boolean canPickItem = bypassInventoryCheck || inventory.findSlotMatchingItem(resultStack) != -1;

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
            guiGraphics.renderItem(resultStack, rect.left(), rect.top());
        }
    }

    private void renderTooltip(final GuiGraphics guiGraphics, final int mouseX, final int mouseY) {
        final Optional<ItemStack> resultStack = this.getSelectedResultItem(mouseX, mouseY);

        if (resultStack.isEmpty()) return;

        guiGraphics.renderTooltip(this.font, resultStack.get(), mouseX, mouseY);
    }

}
