package com.core.jellymarkdown.model;

public class TocItem {
    private final int level;
    private final String title;
    private final String anchorId;
    private final int sourceStartOffset;

    public TocItem(int level, String title, String anchorId, int sourceStartOffset) {
        this.level = level;
        this.title = title;
        this.anchorId = anchorId;
        this.sourceStartOffset = sourceStartOffset;
    }

    public int getLevel() {
        return level;
    }

    public String getTitle() {
        return title;
    }

    public String getAnchorId() {
        return anchorId;
    }

    public int getSourceStartOffset() {
        return sourceStartOffset;
    }
}
