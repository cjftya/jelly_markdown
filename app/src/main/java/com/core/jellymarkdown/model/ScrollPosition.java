package com.core.jellymarkdown.model;

public final class ScrollPosition {
    private final String anchorId;
    private final double ratio;

    private ScrollPosition(String anchorId, double ratio) {
        this.anchorId = anchorId != null ? anchorId : "";
        this.ratio = ratio;
    }

    public static ScrollPosition empty() {
        return new ScrollPosition("", 0.0);
    }

    public static ScrollPosition of(String anchorId, double ratio) {
        return new ScrollPosition(anchorId, ratio);
    }

    public String getAnchorId() {
        return anchorId;
    }

    public double getRatio() {
        return ratio;
    }
}
