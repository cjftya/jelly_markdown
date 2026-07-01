package com.core.jellymarkdown;

import com.core.jellymarkdown.render.HeadingAnchorPolicy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class HeadingAnchorPolicyTest {
    @Test
    public void forIndexUsesStableHeadingPrefix() {
        assertEquals("heading-0", HeadingAnchorPolicy.forIndex(0));
        assertEquals("heading-12", HeadingAnchorPolicy.forIndex(12));
    }

    @Test(expected = IllegalArgumentException.class)
    public void forIndexRejectsNegativeIndex() {
        HeadingAnchorPolicy.forIndex(-1);
    }
}
