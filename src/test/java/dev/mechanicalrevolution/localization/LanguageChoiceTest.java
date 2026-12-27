package dev.mechanicalrevolution.localization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LanguageChoiceTest {
	@ParameterizedTest
	@CsvSource({"uk_ua, uk_ua", "ru_ru, ru_ru", "RU_RU, ru_ru", "rpr, ru_ru", "en_us, uk_ua", "de_de, uk_ua", "'', uk_ua"})
	void automaticChoiceFollowsTheGame(String gameLanguage, String expected) {
		assertEquals(expected, LanguageChoice.AUTO.resolve(gameLanguage));
	}

	@Test
	void unknownGameLanguageStillGivesATranslation() {
		assertEquals("uk_ua", LanguageChoice.AUTO.resolve(null));
	}

	@Test
	void explicitChoiceIgnoresTheGame() {
		assertEquals("uk_ua", LanguageChoice.UKRAINIAN.resolve("ru_ru"));
		assertEquals("ru_ru", LanguageChoice.RUSSIAN.resolve("uk_ua"));
	}

	@Test
	void namesInTheSettingsFileSurviveARoundTrip() {
		for (LanguageChoice choice : LanguageChoice.values()) {
			assertEquals(choice, LanguageChoice.byId(choice.id()));
		}

		assertEquals(LanguageChoice.AUTO, LanguageChoice.byId("klingon"));
		assertEquals(LanguageChoice.AUTO, LanguageChoice.byId(null));
	}
}
