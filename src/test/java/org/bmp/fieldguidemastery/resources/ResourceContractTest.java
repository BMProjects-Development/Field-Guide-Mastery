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
        var keys = Pattern.compile("\"((?:mastery|key\\.mastery|key\\.categories\\.fieldguidemastery|item\\.fieldguidemastery|itemGroup\\.fieldguidemastery)[a-zA-Z0-9_.]*)\"");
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
    @Test void runtimeAssetsContainOnlyLanguagesBookModelAndAtlasSourceWithoutBundledGraphics() throws Exception {
        try (var paths = Files.walk(ROOT.resolve("resources/assets"))) {
            for (var path : paths.filter(Files::isRegularFile).toList()) {
                assertTrue(path.toString().replace('\\','/').matches(".*/(?:fieldguidemastery/(?:lang/(en_us|ru_ru)|models/item/field_guide)|minecraft/atlases/blocks)\\.json"),
                        () -> "Unexpected bundled asset: " + path);
            }
        }
        var model = resource("assets/fieldguidemastery/models/item/field_guide.json");
        assertEquals("minecraft:item/generated", model.get("parent").getAsString());
        assertEquals("fieldguide:gui/icons/book", model.getAsJsonObject("textures").get("layer0").getAsString());
    }
    @Test void guiBookTextureIsIncludedInTheItemAtlasAndExistsInFieldGuide() throws Exception {
        var model = resource("assets/fieldguidemastery/models/item/field_guide.json");
        String texture = model.getAsJsonObject("textures").get("layer0").getAsString();
        var sources = resource("assets/minecraft/atlases/blocks.json").getAsJsonArray("sources");
        assertTrue(sources.asList().stream().map(JsonElement::getAsJsonObject).anyMatch(source ->
                source.get("type").getAsString().equals("minecraft:single") && source.get("resource").getAsString().equals(texture)),
                "GUI textures used by item models must be explicitly stitched into the blocks atlas");
        String[] id = texture.split(":", 2);
        try (var png = getClass().getResourceAsStream("/assets/" + id[0] + "/textures/" + id[1] + ".png")) {
            assertNotNull(png, "Book texture must exist in the Field Guide dependency");
            assertArrayEquals(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10}, png.readNBytes(8));
        }
    }
    @Test void guideBookRecipeUsesBookAndFourShortGrassAndUnlocksInRecipeBook() throws Exception {
        var recipe = resource("data/fieldguidemastery/recipe/field_guide.json");
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        assertEquals(List.of(" G ", "GBG", " G "), recipe.getAsJsonArray("pattern").asList().stream().map(JsonElement::getAsString).toList());
        assertEquals("minecraft:book", recipe.getAsJsonObject("key").getAsJsonObject("B").get("item").getAsString());
        assertEquals("minecraft:short_grass", recipe.getAsJsonObject("key").getAsJsonObject("G").get("item").getAsString());
        assertEquals("fieldguidemastery:field_guide", recipe.getAsJsonObject("result").get("id").getAsString());
        assertEquals(1, recipe.getAsJsonObject("result").get("count").getAsInt());
        var unlock = resource("data/fieldguidemastery/advancement/recipes/misc/field_guide.json");
        assertEquals("minecraft:inventory_changed", unlock.getAsJsonObject("criteria").getAsJsonObject("has_book").get("trigger").getAsString());
        assertEquals("minecraft:book", unlock.getAsJsonObject("criteria").getAsJsonObject("has_book").getAsJsonObject("conditions")
                .getAsJsonArray("items").get(0).getAsJsonObject().get("items").getAsString());
        assertEquals("fieldguidemastery:field_guide", unlock.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString());
    }
    private static JsonObject resource(String path) throws Exception {
        return JsonParser.parseString(Files.readString(ROOT.resolve("resources").resolve(path))).getAsJsonObject();
    }
    @Test void mixinsContainOnlyNativeUnlockObservationAndRequiredAccessors() throws Exception {
        var json = JsonParser.parseString(Files.readString(ROOT.resolve("resources/fieldguidemastery.mixins.json"))).getAsJsonObject();
        assertEquals(List.of("GuideProgressMixin", "ServerAdvancementManagerAccessor"), json.getAsJsonArray("mixins").asList().stream().map(JsonElement::getAsString).toList());
        assertEquals(List.of("client.EntryScreenAccessor"), json.getAsJsonArray("client").asList().stream().map(JsonElement::getAsString).toList());
    }
}
