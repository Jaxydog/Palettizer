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
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import dev.jaxydog.palettizer.utility.ColorARGB;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ColorEditBox extends EditBox {

    public ColorEditBox(final Font font, final ScreenRectangle rect, final @Nullable ColorEditBox editBox) {
        super(font, rect.left(), rect.top(), rect.width(), rect.height(), editBox, Component.empty());
    }

    public Optional<ColorARGB> getValueColor() {
        return Format.matchFirst(this.getValue().trim(), Format.HEX, Format.RGB, Format.SCALED_RGB);
    }

    public record Format(Pattern pattern, Function<Matcher, Optional<ColorARGB>> parse) {

        public static final Format HEX = new Format(
            "^(#|0x)?([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$", //
            matcher -> {
                final String matched = matcher.group(2);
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
        );
        public static final Format RGB = new Format(
            "^(rgb|RGB)\\((\\d{1,3}), ?(\\d{1,3}), ?(\\d{1,3})(, ?(\\d{1,3}))?\\)$",
            matcher -> {
                final String matchedR = matcher.group(2);
                final String matchedG = matcher.group(3);
                final String matchedB = matcher.group(4);
                final @Nullable String matchedA = matcher.group(6);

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
        );
        public static final Format SCALED_RGB = new Format(
            "^(rgb|RGB)\\(([01](\\.\\d+)?), ?([01](\\.\\d+)?), ?([01](\\.\\d+)?)(, ?([01](\\.\\d+)?))?\\)$",
            matcher -> {
                final String matchedR = matcher.group(2);
                final String matchedG = matcher.group(4);
                final String matchedB = matcher.group(6);
                final @Nullable String matchedA = matcher.group(9);

                final float a, r, g, b;

                try {
                    a = Objects.isNull(matchedA) ? 0xFF : Float.parseFloat(matchedA);
                    r = Float.parseFloat(matchedR);
                    g = Float.parseFloat(matchedG);
                    b = Float.parseFloat(matchedB);
                } catch (final NumberFormatException ignored) {
                    return Optional.empty();
                }

                return Optional.of(ColorARGB.fromScaled(r, g, b, a));
            }
        );

        public Format(final String pattern, final Function<Matcher, Optional<ColorARGB>> parse) {
            this(Pattern.compile(pattern), parse);
        }

        public static Optional<ColorARGB> matchFirst(final String input, final Format... formats) {
            for (final Format format : formats) {
                final Optional<ColorARGB> result = format.match(input);

                if (result.isPresent()) return result;
            }

            return Optional.empty();
        }

        public Optional<ColorARGB> match(final String input) {
            final Matcher matcher = this.pattern().matcher(input);

            if (!matcher.matches()) return Optional.empty();

            return this.parse().apply(matcher);
        }

    }

}
