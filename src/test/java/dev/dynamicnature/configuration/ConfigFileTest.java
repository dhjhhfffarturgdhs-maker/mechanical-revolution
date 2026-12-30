package dev.dynamicnature.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.text.ParseException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
    private enum Taste { SWEET, SOUR }

    private final ConfigFile.Builder builder = new ConfigFile.Builder();
    private ConfigFile.Flag flag;
    private ConfigFile.Whole whole;
    private ConfigFile.Decimal decimal;
    private ConfigFile.Choice<Taste> choice;
    private ConfigFile.Words words;
    private ConfigFile config;

    @TempDir
    private Path folder;
    private Path file;

    @BeforeEach
    void create() {
        builder.section("first", "The first section", "test.");
        flag = builder.flag("flag", "A switch", true);
        whole = builder.number("whole", "A whole number", 5, 1, 10);
        builder.section("second", "The second section", "test.");
        decimal = builder.number("decimal", "A number with decimals", 0.5, 0.0, 2.0);
        choice = builder.choice("choice", "One of two", Taste.SWEET);
        words = builder.words("words", "Some words", "one", "two");
        config = builder.build();
        file = folder.resolve("config").resolve("test.toml");
    }

    private void write(String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    @Test
    void aNewFileContainsEverythingAndIsReadBackUnchanged() throws Exception {
        config.load(file);
        flag.set(false);
        whole.set(7);
        decimal.set(1.25);
        choice.set(Taste.SOUR);
        words.set(List.of("a \"quoted\" word", "back\\slash", "#no comment"));
        config.save();
        String text = Files.readString(file);

        flag.set(true);
        whole.set(1);
        decimal.set(0.0);
        choice.set(Taste.SWEET);
        words.set(List.of());
        config.reload();
        assertFalse(flag.get());
        assertEquals(7, whole.get());
        assertEquals(1.25, decimal.get());
        assertEquals(Taste.SOUR, choice.get());
        assertEquals(List.of("a \"quoted\" word", "back\\slash", "#no comment"), words.get());
        assertEquals(text, Files.readString(file), "a correct file must not be written again");
    }

    @Test
    void wrongValuesAreReplacedAndTheFileIsCorrected() throws Exception {
        write("""
                [first]
                flag = 12
                whole = 99
                [second]
                decimal = "much"
                choice = "bitter"
                """);
        config.load(file);
        assertTrue(flag.get());
        assertEquals(10, whole.get(), "too large numbers become the largest allowed one");
        assertEquals(0.5, decimal.get());
        assertEquals(Taste.SWEET, choice.get());
        assertEquals(List.of("one", "two"), words.get(), "a missing line means the default");
        assertEquals(config.toText(), Files.readString(file));
    }

    @Test
    void peopleMayWriteALittleDifferently() throws Exception {
        write("""
                # my own remark
                [ first ]
                whole=3   # not so many
                flag   =   false

                [second]
                words = [
                    'three', # single quotes are fine
                    "four",
                ]
                decimal = 1
                choice = sour
                """.replace("choice = sour", "choice = \"sour\""));
        config.load(file);
        assertFalse(flag.get());
        assertEquals(3, whole.get());
        assertEquals(1.0, decimal.get());
        assertEquals(Taste.SOUR, choice.get());
        assertEquals(List.of("three", "four"), words.get());
    }

    @Test
    void aMistakeInTheFileChangesNothingAndNamesTheLine() throws Exception {
        config.load(file);
        whole.set(4);
        write("[first]\nflag = false\nwhole = \n");
        ParseException mistake = assertThrows(ParseException.class, config::reload);
        assertEquals(3, mistake.getErrorOffset());
        assertTrue(flag.get(), "no value may change if one line is wrong");
        assertEquals(4, whole.get());
    }

    @Test
    void anUnreadableFileIsKeptAtTheStart() throws Exception {
        write("this is not a settings file");
        config.load(file);
        assertEquals("this is not a settings file", Files.readString(file.resolveSibling("test.toml.broken")));
        assertEquals(config.toText(), Files.readString(file));
        assertEquals(5, whole.get());
    }

    @Test
    void editsAreNoticed() throws Exception {
        config.load(file);
        assertFalse(config.isEdited());
        Files.writeString(file, config.toText().replace("whole = 5", "whole = 6"));
        Files.setLastModifiedTime(file, FileTime.fromMillis(Files.getLastModifiedTime(file).toMillis() + 5000));
        assertTrue(config.isEdited());
        config.reload();
        assertFalse(config.isEdited());
        assertEquals(6, whole.get());
    }

    @Test
    void mistakesAreExplained() {
        for (String text : List.of("[first", "name", "name =", "name = maybe", "name = \"open", "name = [1, 2", "name = 1 2", "= 1")) {
            assertThrows(ParseException.class, () -> ConfigText.read(text), text);
        }
    }

    @Test
    void theRealFilesHaveSensibleDefaults() throws Exception {
        for (ConfigFile real : List.of(CommonConfig.FILE, ClientConfig.FILE)) {
            Map<String, Object> read = ConfigText.read(real.toText());
            assertEquals(real.values().size(), read.size(), "two values of one section have the same name");
            assertEquals(real.values().size(), real.values().stream().map(ConfigFile.Value::key).distinct().count(), "two values have the same translation key");
        }
        assertEquals(ClientSettings.DEFAULT, ClientConfig.read());
        assertEquals(NatureSettings.DEFAULT, CommonConfig.read());
    }
}
