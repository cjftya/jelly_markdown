package com.core.jellymarkdown;

import com.core.jellymarkdown.theme.ThemeConfig;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ThemeConfigTest {

    @Test
    public void systemModeFollowsSystemNightState() {
        ThemeConfig config = new ThemeConfig(
                ThemeConfig.MODE_SYSTEM,
                "#FAF9F6", "#1B1B1F",
                "#121318", "#E4E2E6"
        );

        assertTrue(config.isSystemMode());
        assertFalse(config.resolveIsDark(false));
        assertTrue(config.resolveIsDark(true));

        assertEquals("#FAF9F6", config.getActiveBg(false));
        assertEquals("#1B1B1F", config.getActiveText(false));
        assertEquals("#121318", config.getActiveBg(true));
        assertEquals("#E4E2E6", config.getActiveText(true));
    }

    @Test
    public void explicitLightAndDarkOverrideSystemState() {
        ThemeConfig light = new ThemeConfig(ThemeConfig.MODE_LIGHT, "#FFFFFF", "#000000", "#000000", "#FFFFFF");
        assertTrue(light.isLightMode());
        assertFalse(light.resolveIsDark(true));
        assertFalse(light.resolveIsDark(false));

        ThemeConfig dark = new ThemeConfig(ThemeConfig.MODE_DARK, "#FFFFFF", "#000000", "#000000", "#FFFFFF");
        assertTrue(dark.isDarkMode());
        assertTrue(dark.resolveIsDark(false));
        assertTrue(dark.resolveIsDark(true));
    }

    @Test
    public void unknownOrNullModeDefaultsToSystem() {
        ThemeConfig config = new ThemeConfig("invalid", "#FFFFFF", "#000000", "#000000", "#FFFFFF");
        assertEquals(ThemeConfig.MODE_SYSTEM, config.getMode());
        assertTrue(config.isSystemMode());
    }
}
