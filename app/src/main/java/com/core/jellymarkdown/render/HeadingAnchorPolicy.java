package com.core.jellymarkdown.render;

public final class HeadingAnchorPolicy {
    private static final String PREFIX = "heading-";

    private HeadingAnchorPolicy() {
    }

    public static String forIndex(int headingIndex) {
        if (headingIndex < 0) {
            throw new IllegalArgumentException("headingIndex must be >= 0");
        }
        return PREFIX + headingIndex;
    }
}
