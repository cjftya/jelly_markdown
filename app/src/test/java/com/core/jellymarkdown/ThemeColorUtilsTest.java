package com.core.jellymarkdown;

import com.core.jellymarkdown.theme.ThemeColorUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ThemeColorUtilsTest {

    @Test
    public void isValidHexValidatesSixDigitHex() {
        assertTrue(ThemeColorUtils.isValidHex("#FFFFFF"));
        assertTrue(ThemeColorUtils.isValidHex("#1a2b3c"));
        assertFalse(ThemeColorUtils.isValidHex("FFFFFF"));
        assertFalse(ThemeColorUtils.isValidHex("#FFF"));
        assertFalse(ThemeColorUtils.isValidHex("#GGGGGG"));
        assertFalse(ThemeColorUtils.isValidHex(null));
    }

    @Test
    public void toHexFormatsColorWithoutAlpha() {
        assertEquals("#FFFFFF", ThemeColorUtils.toHex(0xFFFFFFFF));
        assertEquals("#121318", ThemeColorUtils.toHex(0xFF121318));
        assertEquals("#000000", ThemeColorUtils.toHex(0x00000000));
    }
}
