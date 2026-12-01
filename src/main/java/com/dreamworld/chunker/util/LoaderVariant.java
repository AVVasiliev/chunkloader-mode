package com.dreamworld.chunker.util;

import com.dreamworld.chunker.Config;

public enum LoaderVariant {

    ONE(0, "1x1", 1),
    THREE(1, "3x3", 3),
    FIVE(2, "5x5", 5),
    SEVEN(3, "7x7", 7);

    private final int meta;
    private final String label;
    private final int defaultSide;

    LoaderVariant(int meta, String label, int defaultSide) {
        this.meta = meta;
        this.label = label;
        this.defaultSide = defaultSide;
    }

    public int getMeta() {
        return meta;
    }

    public String getLabel() {
        return label;
    }

    public int getDefaultSide() {
        return defaultSide;
    }

    public int getSide() {
        int configured = Config.variantChunks[meta];
        int side = (int) Math.round(Math.sqrt(Math.max(1, configured)));
        if (side < 1) {
            side = 1;
        }
        if (side % 2 == 0) {
            side++;
        }
        return side;
    }

    public int getChunks() {
        int side = getSide();
        return side * side;
    }

    public static LoaderVariant byMeta(int meta) {
        LoaderVariant[] values = values();
        if (meta < 0 || meta >= values.length) {
            return ONE;
        }
        return values[meta];
    }

    public static LoaderVariant byName(String name) {
        if (name == null) {
            return null;
        }
        String normalized = name.toLowerCase()
            .replace("×", "x")
            .replace(" ", "");
        for (LoaderVariant variant : values()) {
            if (variant.label.equals(normalized) || variant.name()
                .toLowerCase()
                .equals(normalized)) {
                return variant;
            }
        }
        return null;
    }

    public static int defaultChunks(int meta) {
        LoaderVariant[] values = values();
        if (meta < 0 || meta >= values.length) {
            return 1;
        }
        int side = values[meta].defaultSide;
        return side * side;
    }
}
