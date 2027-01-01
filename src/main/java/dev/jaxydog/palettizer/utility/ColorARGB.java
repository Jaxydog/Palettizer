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

package dev.jaxydog.palettizer.utility;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public record ColorARGB(int argb) {

    private static final int DEFAULT_ALPHA = 0xFF;
    private static final float DEFAULT_SCALED_ALPHA = 1F;

    public ColorARGB(final int r, final int g, final int b) {
        this(r, g, b, DEFAULT_ALPHA);
    }

    public ColorARGB(final int r, final int g, final int b, final int a) {
        this(pack(r, g, b, a));
    }

    public static ColorARGB fromScaled(final float r, final float g, final float b) {
        return ColorARGB.fromScaled(r, g, b, DEFAULT_SCALED_ALPHA);
    }

    public static ColorARGB fromScaled(final float r, final float g, final float b, final float a) {
        return new ColorARGB(
            Mth.clamp((int) (r * 255F), 0, 255),
            Mth.clamp((int) (g * 255F), 0, 255),
            Mth.clamp((int) (b * 255F), 0, 255),
            Mth.clamp((int) (a * 255F), 0, 255)
        );
    }

    private static int pack(int r, int g, int b, int a) {
        a = (a & 0xFF) << 24;
        r = (r & 0xFF) << 16;
        g = (g & 0xFF) << 8;
        b = b & 0xFF;

        return a | r | g | b;
    }

    private static int unpackA(final int argb) {
        return (argb >> 24) & 0xFF;
    }

    private static int unpackR(final int argb) {
        return (argb >> 16) & 0xFF;
    }

    private static int unpackG(final int argb) {
        return (argb >> 8) & 0xFF;
    }

    private static int unpackB(final int argb) {
        return argb & 0xFF;
    }

    public static Optional<ColorARGB> average(final Collection<ColorARGB> colors) {
        final int size = colors.size();

        if (size == 0) return Optional.empty();

        long a = 0;
        long r = 0;
        long g = 0;
        long b = 0;

        for (final ColorARGB color : colors) {
            a += color.a();
            r += color.r();
            g += color.g();
            b += color.b();
        }

        return Optional.of(new ColorARGB((int) (r / size), (int) (g / size), (int) (b / size), (int) (a / size)));
    }

    public int rgb() {
        return this.argb() & 0x00FFFFFF;
    }

    public int a() {
        return unpackA(this.argb());
    }

    public int r() {
        return unpackR(this.argb());
    }

    public int g() {
        return unpackG(this.argb());
    }

    public int b() {
        return unpackB(this.argb());
    }

    public double[] scaledRGBA() {
        return new double[] {
            this.scaledR(), this.scaledG(), this.scaledB(), this.scaledA()
        };
    }

    public double scaledA() {
        return (double) this.a() / 255D;
    }

    public double scaledR() {
        return (double) this.r() / 255D;
    }

    public double scaledG() {
        return (double) this.g() / 255D;
    }

    public double scaledB() {
        return (double) this.b() / 255D;
    }

    public long deltaA(final ColorARGB other) {
        return Math.abs((long) this.a() - (long) other.a());
    }

    public double deltaRGB(final ColorARGB other) {
        // implements https://www.compuphase.com/cmetric.htm

        final long rMean = ((long) this.r() + (long) other.r()) / 2;
        final long r = (long) this.r() - (long) other.r();
        final long g = (long) this.g() - (long) other.g();
        final long b = (long) this.b() - (long) other.b();

        return Math.sqrt((((512 + rMean) * r * r) >> 8) + (4 * g * g) + (((767 - rMean) * b * b) >> 8));
    }

    @Override
    public final boolean equals(final Object other) {
        if (other instanceof final ColorARGB otherColor) {
            return this.argb() == otherColor.argb();
        }

        return Objects.equals(this, other);
    }

    @Override
    public final String toString() {
        if (this.a() == 0xFF) {
            return String.format("#%06X", this.rgb());
        } else {
            return String.format("#%08X", this.argb());
        }
    }

}
