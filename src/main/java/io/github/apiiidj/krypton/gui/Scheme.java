package io.github.apiiidj.krypton.gui;

/**
 * A Material 3 dark colour scheme derived from one seed colour. All values are ARGB.
 *
 * <p>Tones follow the M3 dark mapping. Tonal palettes are built in OKLab instead of HCT: for a
 * grey of tone {@code T} the OKLab lightness is exactly {@code (T + 16) / 116}, which keeps the
 * contrast relationships of the specification while staying small enough to maintain.
 */
public record Scheme(
    int primary, int onPrimary, int primaryContainer, int onPrimaryContainer,
    int secondaryContainer, int onSecondaryContainer,
    int surface, int surfaceContainerLow, int surfaceContainer, int surfaceContainerHigh, int surfaceContainerHighest,
    int onSurface, int onSurfaceVariant, int outline, int outlineVariant,
    int inverseSurface, int inverseOnSurface, int error
) {
    public record Accent(String key, int seed) {}

    public static final Accent[] ACCENTS = {
        new Accent("krypton", 0xFF4CD9A0),
        new Accent("violet", 0xFF7C5CD6),
        new Accent("blue", 0xFF4C8DF6),
        new Accent("pink", 0xFFE96AA8),
        new Accent("red", 0xFFEF5350),
        new Accent("amber", 0xFFF2A93B)
    };

    public static Scheme dark(int seed) {
        double hue = hue(seed);
        Palette primary = new Palette(hue, 0.13);
        Palette secondary = new Palette(hue, 0.045);
        Palette neutral = new Palette(hue, 0.010);
        Palette neutralVariant = new Palette(hue, 0.018);

        return new Scheme(
            primary.tone(80), primary.tone(20), primary.tone(30), primary.tone(90),
            secondary.tone(30), secondary.tone(90),
            neutral.tone(6), neutral.tone(10), neutral.tone(12), neutral.tone(17), neutral.tone(22),
            neutral.tone(90), neutralVariant.tone(80), neutralVariant.tone(60), neutralVariant.tone(30),
            neutral.tone(90), neutral.tone(20), 0xFFFFB4AB
        );
    }

    public static int withAlpha(int argb, double alpha) {
        int a = (int) Math.round(((argb >>> 24) & 0xFF) * Math.clamp(alpha, 0, 1));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int mix(int from, int to, double t) {
        double k = Math.clamp(t, 0, 1);
        int a = lerp(from >>> 24, to >>> 24, k);
        int r = lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, k);
        int g = lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, k);
        int b = lerp(from & 0xFF, to & 0xFF, k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerp(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * t);
    }

    private record Palette(double hue, double chroma) {
        int tone(int tone) {
            double y = tone > 8 ? Math.pow((tone + 16) / 116.0, 3) : tone / 903.3;
            double lightness = Math.cbrt(y);

            // Reduce chroma until the colour fits into sRGB.
            for (double c = chroma; c > 0; c -= 0.004) {
                double[] rgb = toLinearSrgb(lightness, c * Math.cos(hue), c * Math.sin(hue));
                if (inGamut(rgb)) return pack(rgb);
            }

            return pack(toLinearSrgb(lightness, 0, 0));
        }
    }

    private static double[] toLinearSrgb(double lightness, double a, double b) {
        double l = lightness + 0.3963377774 * a + 0.2158037573 * b;
        double m = lightness - 0.1055613458 * a - 0.0638541728 * b;
        double s = lightness - 0.0894841775 * a - 1.2914855480 * b;

        l = l * l * l;
        m = m * m * m;
        s = s * s * s;

        return new double[] {
            4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
            -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
            -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        };
    }

    private static double hue(int argb) {
        double r = linear((argb >> 16) & 0xFF);
        double g = linear((argb >> 8) & 0xFF);
        double b = linear(argb & 0xFF);

        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);

        double labA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s;
        double labB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s;
        return Math.atan2(labB, labA);
    }

    private static boolean inGamut(double[] rgb) {
        for (double v : rgb) {
            if (v < -0.0005 || v > 1.0005) return false;
        }
        return true;
    }

    private static double linear(int channel) {
        double v = channel / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static int pack(double[] linearRgb) {
        int out = 0xFF000000;
        for (int i = 0; i < 3; i++) {
            double v = Math.clamp(linearRgb[i], 0, 1);
            double encoded = v <= 0.0031308 ? v * 12.92 : 1.055 * Math.pow(v, 1 / 2.4) - 0.055;
            out |= (int) Math.round(encoded * 255) << (16 - i * 8);
        }
        return out;
    }
}
