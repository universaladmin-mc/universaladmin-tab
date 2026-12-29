package dev.universaladmin.tab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.universaladmin.localization.MessageBundles;
import dev.universaladmin.settings.SettingKey;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PluginFilesTest {

    @Test
    void everySettingHasANameAndADescriptionInBothLanguages() throws Exception {
        Map<String, String> english = bundled("en_US");
        Map<String, String> german = bundled("de_DE");

        assertEquals(english.keySet(), german.keySet());
        for (SettingKey<?> key : List.of(TabModule.NICK_GROUP, TabModule.VANISH_MARKER, TabModule.STAFF_MODE_MARKER,
                TabModule.MARKERS_ON_NAME_TAGS)) {
            assertTrue(english.containsKey("settings.entry." + key.configPath() + ".name"), key.configPath());
            assertTrue(english.containsKey("settings.entry." + key.configPath() + ".description"), key.configPath());
        }
    }

    @Test
    void comparesVersions() {
        assertTrue(ApiVersion.compare("5.4.0", "6") < 0);
        assertEquals(0, ApiVersion.compare("6.0.0", "6"));
        assertTrue(ApiVersion.compare("6.3.0-SNAPSHOT", "6") > 0);
        assertTrue(ApiVersion.compare("1.10", "1.6") > 0);
    }

    private static Map<String, String> bundled(String locale) throws Exception {
        try (var in = PluginFilesTest.class.getResourceAsStream("/lang/" + locale + ".yml")) {
            return MessageBundles.read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
