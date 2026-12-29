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

package dev.jaxydog.palettizer.screen.components;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import dev.jaxydog.palettizer.utility.ColorARGB;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ColorEditBox extends EditBox {

    private static final Pattern HEX_PATTERN = Pattern.compile("^(#|0x)?([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");
    private static final Pattern RGB_PATTERN = Pattern
        .compile("^(rgb|RGB)\\((\\d{1,3}), ?(\\d{1,3}), ?(\\d{1,3})(, ?(\\d{1,3}))?\\)$");

    public ColorEditBox(
        final Font font,
        final int x,
        final int y,
        final int width,
        final int height,
        final Component message
    )
    {
        super(font, x, y, width, height, message);
    }

    public ColorEditBox(
        final Font font,
        final int x,
        final int y,
        final int width,
        final int height,
        final @Nullable ColorEditBox editBox,
        final Component message
    )
    {
        super(font, x, y, width, height, editBox, message);
    }

    public Optional<ColorARGB> getValueColor() {
        String value = this.getValue().trim();

        final Matcher hexMatcher = ColorEditBox.HEX_PATTERN.matcher(value);

        if (hexMatcher.matches()) {
            final String matched = hexMatcher.group(2);
            final int argb;

            try {
                argb = Long.valueOf(matched, 16).intValue();
            } catch (final NumberFormatException ignored) {
                return Optional.empty();
            }

            if (matched.length() == 6) {
                return Optional.of(new ColorARGB(0xFF000000 | argb));
            } else {
                return Optional.of(new ColorARGB(argb));
            }
        }

        final Matcher rgbMatcher = ColorEditBox.RGB_PATTERN.matcher(value);

        if (rgbMatcher.matches()) {
            final String matchedR = rgbMatcher.group(2);
            final String matchedG = rgbMatcher.group(3);
            final String matchedB = rgbMatcher.group(4);
            final @Nullable String matchedA = rgbMatcher.group(6);

            final int a, r, g, b;

            try {
                a = Objects.isNull(matchedA) ? 0xFF : Integer.parseInt(matchedA);
                r = Integer.parseInt(matchedR);
                g = Integer.parseInt(matchedG);
                b = Integer.parseInt(matchedB);
            } catch (final NumberFormatException ignored) {
                return Optional.empty();
            }

            return Optional.of(new ColorARGB(r, g, b, a));
        }

        return Optional.empty();
    }

}
