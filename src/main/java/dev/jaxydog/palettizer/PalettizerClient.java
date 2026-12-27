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

package dev.jaxydog.palettizer;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;

import dev.jaxydog.palettizer.screen.PalettizerScreen;
import dev.jaxydog.palettizer.utility.ColorCache;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.util.Lazy;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

@OnlyIn(Dist.CLIENT)
@Mod(value = PalettizerClient.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = PalettizerClient.MOD_ID, value = Dist.CLIENT)
public final class PalettizerClient {

    public static final String MOD_ID = "palettizer";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final Lazy<KeyMapping> GUI_KEY_MAPPING = Lazy
        .of(
            () -> new KeyMapping(
                "key.palettizer.open_gui",
                KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                "key.categories.misc"
            )
        );

    private static ModContainer container;

    public PalettizerClient(final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        PalettizerClient.container = container;
    }

    @SubscribeEvent
    private static void onClientSetup(final FMLClientSetupEvent event) {
        final String name = PalettizerClient.container.getModInfo().getDisplayName();
        final String version = PalettizerClient.container.getModInfo().getVersion().toString();

        PalettizerClient.LOGGER.info("{} v{} has loaded! Happy picking!", name, version);
    }

    @SubscribeEvent
    private static void onModelsBaked(final ModelEvent.BakingCompleted event) {
        // Generation can take a long time, so throw it onto the background executor so the game can still load quickly.
        Util.backgroundExecutor().execute(() -> ColorCache.INSTANCE.regenerate());
    }

    @SubscribeEvent
    private static void registerKeyMappings(final RegisterKeyMappingsEvent event) {
        event.register(PalettizerClient.GUI_KEY_MAPPING.get());
    }

    @SubscribeEvent
    private static void onClientTick(final ClientTickEvent.Post event) {
        while (PalettizerClient.GUI_KEY_MAPPING.get().consumeClick()) {
            Minecraft.getInstance().setScreen(PalettizerScreen.INSTANCE.get());
        }
    }

}
