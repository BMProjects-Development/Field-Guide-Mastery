package org.bmp.fieldguidemastery.resources;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class ResourceContractTest {
    private static final Path ROOT = Path.of("src/main");
    private static JsonObject language(String locale) throws Exception {
        return JsonParser.parseString(Files.readString(ROOT.resolve("resources/assets/fieldguidemastery/lang/" + locale + ".json"))).getAsJsonObject();
    }
    @Test void bothLanguagesCoverEveryLiteralMasteryTranslationAndHaveMatchingArguments() throws Exception {
        var en = language("en_us"); var ru = language("ru_ru"); assertEquals(en.keySet(), ru.keySet());
        var keys = Pattern.compile("\"((?:mastery|key\\.mastery|key\\.categories\\.fieldguidemastery)[a-zA-Z0-9_.]*)\"");
        try (var paths = Files.walk(ROOT.resolve("java"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                var matcher = keys.matcher(Files.readString(path));
                while(matcher.find()) {
                    String key = matcher.group(1);
                    if (!key.endsWith(".") && !key.equals("mastery")) assertTrue(en.has(key), () -> path + " has untranslated key " + key);
                }
            }
        }
        var arguments = Pattern.compile("%(?:[0-9]+\\$)?s");
        for (String key : en.keySet()) assertEquals(arguments.matcher(en.get(key).getAsString()).results().count(),
                arguments.matcher(ru.get(key).getAsString()).results().count(), "Argument count differs: " + key);
    }
    @Test void runtimeAssetsContainOnlyOwnLanguageFilesWithoutBundledGraphics() throws Exception {
        try (var paths = Files.walk(ROOT.resolve("resources/assets"))) {
            for (var path : paths.filter(Files::isRegularFile).toList()) {
                assertTrue(path.toString().replace('\\','/').matches(".*/fieldguidemastery/lang/(en_us|ru_ru)\\.json"),
                        () -> "Unexpected bundled asset: " + path);
            }
        }
    }
    @Test void mixinsContainOnlyNativeUnlockObservationAndRequiredAccessors() throws Exception {
        var json = JsonParser.parseString(Files.readString(ROOT.resolve("resources/fieldguidemastery.mixins.json"))).getAsJsonObject();
        assertEquals(List.of("GuideProgressMixin", "ServerAdvancementManagerAccessor"), json.getAsJsonArray("mixins").asList().stream().map(JsonElement::getAsString).toList());
        var client = JsonParser.parseString(Files.readString(ROOT.resolve("resources/fieldguidemastery.client.mixins.json"))).getAsJsonObject();
        assertFalse(client.get("required").getAsBoolean());
        assertEquals(List.of("EntryScreenAccessor"), client.getAsJsonArray("client").asList().stream().map(JsonElement::getAsString).toList());
    }
}
