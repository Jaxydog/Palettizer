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

package dev.jaxydog.palettizer.utility;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import dev.jaxydog.palettizer.PalettizerClient;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BuiltInModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

@OnlyIn(Dist.CLIENT)
public final class ColorCache {

    public static final ColorCache INSTANCE = new ColorCache();

    // When ranking, lower is better.
    private static final double RANKING_INITIAL_VALUE = 0D;
    // Color differences lead to a worse ranking.
    private static final double RANKING_DELTA_RGB_WEIGHT = 1D;
    // Alpha differences are much more impactful than color differences.
    private static final double RANKING_DELTA_A_WEIGHT = 4D;
    // Exact color matches are weighed really high.
    private static final double RANKING_EXACT_MATCH_WEIGHT = -16D;
    // Any colors with a ranking above this value are dropped.
    private static final double RANKING_FILTER_CUTOFF = 256D;

    private final Map<ResourceLocation, ColorData> inner = new Object2ObjectOpenHashMap<>();

    public List<ResourceLocation> rank(final ColorARGB target) {
        final Map<ResourceLocation, Double> locations = new Object2DoubleOpenHashMap<>(this.inner.size());

        for (final Map.Entry<ResourceLocation, ColorData> entry : this.inner.entrySet()) {
            locations.put(entry.getKey(), this.rank(target, entry.getValue()));
        }

        return locations
            .entrySet()
            .stream()
            .filter(entry -> entry.getValue() <= ColorCache.RANKING_FILTER_CUTOFF)
            .sorted(Comparator.comparingDouble(Map.Entry::getValue))
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }

    private double rank(final ColorARGB target, final ColorData data) {
        final double averageDeltaRGB = data.average().deltaRGB(target);
        final double averageDeltaA = data.average().deltaA(target);
        final int exactMatches = data.counts().getOrDefault(target, 0);

        return ColorCache.RANKING_INITIAL_VALUE +
            (averageDeltaA * ColorCache.RANKING_DELTA_A_WEIGHT) +
            (averageDeltaRGB * ColorCache.RANKING_DELTA_RGB_WEIGHT) +
            (exactMatches * ColorCache.RANKING_EXACT_MATCH_WEIGHT);
    }

    public void regenerate() {
        PalettizerClient.LOGGER.info("Regenerating block color cache...");

        this.inner.clear();

        final BlockModelShaper blockModelShaper = Minecraft.getInstance().getModelManager().getBlockModelShaper();
        final RandomSource randomSource = RandomSource.create();

        for (final Map.Entry<ResourceKey<Block>, Block> entry : BuiltInRegistries.BLOCK.entrySet()) {
            final ResourceLocation blockLocation = entry.getKey().location();
            final Block block = entry.getValue();

            // Block entities use specialized renderers that are not currently supported.
            if (block instanceof EntityBlock) {
                PalettizerClient.LOGGER.debug("Skipping {} as it is a block-entity", blockLocation);

                continue;
            }

            final Item item = block.asItem();

            // Ignore blocks that do not have associated items.
            if (Objects.isNull(item) || item.equals(Items.AIR)) {
                PalettizerClient.LOGGER.debug("Skipping {} as it does not have an item", blockLocation);

                continue;
            }

            final BlockState blockState = block.defaultBlockState();
            final BakedModel blockModel = blockModelShaper.getBlockModel(blockState);

            // Ignore blocks that do not have valid models.
            if (blockModel.equals(blockModelShaper.getModelManager().getMissingModel())) {
                PalettizerClient.LOGGER.debug("Skipping {} as it does not have a model", blockLocation);

                continue;
            }

            if (blockModel instanceof BuiltInModel) {
                PalettizerClient.LOGGER.warn("{} uses a built-in model and may fail to be cached", blockLocation);
            }
            if (blockModel.isCustomRenderer()) {
                PalettizerClient.LOGGER.warn("{} uses a custom renderer and may fail to be cached", blockLocation);
            }

            final ModelData blockModelData;

            // Surround this in a try/catch for the off-chance that another mod expects the level or location to exist.
            try {
                blockModelData = blockModel.getModelData(null, null, blockState, ModelData.EMPTY);
            } catch (final NullPointerException ignored) {
                PalettizerClient.LOGGER.error("Another mod is preventing Palettizer from resolving {}", blockLocation);

                continue;
            }

            final List<BakedQuad> blockModelQuads = new ObjectArrayList<>();

            // Supplying a direction gives culled faces, and supplying `null` gives un-culled faces.
            blockModelQuads.addAll(blockModel.getQuads(blockState, null, randomSource, blockModelData, null));

            for (final Direction direction : Direction.values()) {
                blockModelQuads.addAll(blockModel.getQuads(blockState, direction, randomSource, blockModelData, null));
            }

            // If there are no quads, there are no textures to reference.
            if (blockModelQuads.isEmpty()) {
                PalettizerClient.LOGGER.debug("Skipping {} as it does not contain quads", blockLocation);

                continue;
            }

            final List<ColorARGB> combinedColorAverages = new ObjectArrayList<>();
            final Map<ColorARGB, Integer> combinedColorCounts = new Object2IntOpenHashMap<>();

            for (final BakedQuad blockModelQuad : blockModelQuads) {
                final TextureAtlasSprite blockModelSprite = blockModelQuad.getSprite();
                final Optional<ColorARGB> colorAverage = ColorData.computeAverage(blockModelSprite);
                final Map<ColorARGB, Integer> colorCounts = ColorData.computeCounts(blockModelSprite);

                if (colorAverage.isEmpty() || colorCounts.isEmpty()) continue;

                combinedColorAverages.add(colorAverage.get());

                for (final Map.Entry<ColorARGB, Integer> colorCountsEntry : colorCounts.entrySet()) {
                    combinedColorCounts.compute(colorCountsEntry.getKey(), (key, count) -> {
                        final int newCount = colorCountsEntry.getValue();

                        return Objects.isNull(count) ? newCount : count + newCount;
                    });
                }
            }

            final Optional<ColorARGB> combinedColorAverage = ColorARGB.average(combinedColorAverages);

            // Somehow, there's a block that has a model but is not able to be rendered.
            // This may be the case for built-in or custom renderers.
            if (combinedColorAverage.isEmpty() || combinedColorCounts.isEmpty()) {
                PalettizerClient.LOGGER.debug("Skipping {} as it does not have textures", blockLocation);

                continue;
            }

            this.inner.put(blockLocation, new ColorData(combinedColorAverage.get(), combinedColorCounts));
        }

        PalettizerClient.LOGGER.info("Cached color data for {} entries", this.inner.size());
    }

    public record ColorData(ColorARGB average, Map<ColorARGB, Integer> counts) {

        private static Optional<ColorARGB> computeAverage(final TextureAtlasSprite sprite) {
            final int w = sprite.contents().width();
            final int h = sprite.contents().height();
            final List<ColorARGB> colors = new ObjectArrayList<>(w * h);

            ColorData.forEachPixel(sprite, colors::add);

            return ColorARGB.average(colors);
        }

        private static Map<ColorARGB, Integer> computeCounts(final TextureAtlasSprite sprite) {
            final Map<ColorARGB, Integer> counts = new Object2IntOpenHashMap<>();

            ColorData.forEachPixel(sprite, color -> {
                counts.compute(color, (key, count) -> Objects.isNull(count) ? 1 : count + 1);
            });

            return counts;
        }

        private static void forEachPixel(final TextureAtlasSprite sprite, final Consumer<ColorARGB> consumer) {
            final int w = sprite.contents().width();
            final int h = sprite.contents().height();
            final IntStream frames = IntStream.of(0);

            frames.forEach(frame -> {
                for (int y = 0; y < h; y += 1) {
                    for (int x = 0; x < w; x += 1) {
                        // Images store their colors in the ABGR format, instead of the ARGB format.
                        final ColorARGB abgr = new ColorARGB(sprite.getPixelRGBA(frame, x, y));

                        consumer.accept(new ColorARGB(abgr.b(), abgr.g(), abgr.r(), abgr.a()));
                    }
                }
            });
        }

    }

}
