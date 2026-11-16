package ru.vivt.creditpipeline.documents.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.documents.domain.model.RecognizedPassport;

/**
 * Разбор текста со скана паспорта: подписи полей, MRZ TD3 и нормализация. Фикстуры
 * синтетические, персональных данных в них нет.
 */
class PassportRecognitionParserTest {

    private static final List<String> PASSPORT_TEXT = List.of(
            "РОССИЙСКАЯ ФЕДЕРАЦИЯ",
            "ПАСПОРТ",
            "Фамилия ПЕТРОВА-ВОДКИНА",
            "Имя АННА",
            "Отчество СЕРГЕЕВНА",
            "Пол ЖЕН.",
            "Дата рождения 01.01.1990",
            "Серия 45 09",
            "Номер 123456");

    private static final String MRZ_FIRST = "P<RUSIVANOV<<IVAN<IVANOVICH" + "<".repeat(17);
    private static final String MRZ_SECOND =
            "450912345" + "5" + "RUS" + "900101" + "1" + "M" + "300101" + "5" + "<".repeat(16);

    @Test
    void readsLabeledFieldsAndNormalizesCaseAndDate() {
        RecognizedPassport passport = PassportRecognitionParser.parse(PASSPORT_TEXT);

        assertThat(passport.lastName()).isEqualTo("Петрова-Водкина");
        assertThat(passport.firstName()).isEqualTo("Анна");
        assertThat(passport.middleName()).isEqualTo("Сергеевна");
        assertThat(passport.birthDate()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(passport.passportSeries()).isEqualTo("4509");
        assertThat(passport.passportNumber()).isEqualTo("123456");
        assertThat(passport.confident()).isTrue();
    }

    @Test
    void keepsUnknownMiddleNameEmpty() {
        RecognizedPassport passport = PassportRecognitionParser.parse(
                List.of("Фамилия ИВАНОВ", "Имя ИВАН", "Дата рождения 12.04.1998", "Серия 4509", "Номер 123456"));

        assertThat(passport.middleName()).isNull();
        assertThat(passport.confident()).isTrue();
    }

    @Test
    void readsSeriesAndNumberFromOneLineOnlyAsDigits() {
        RecognizedPassport passport = PassportRecognitionParser.parse(
                List.of("Фамилия ИВАНОВ", "Имя ИВАН", "Дата рождения 12.04.1998", "Серия и номер 45 09 123456"));

        assertThat(passport.passportSeries()).isEqualTo("4509");
        assertThat(passport.passportNumber()).isEqualTo("123456");
    }

    @Test
    void usesMrzWhenTheTextLayerIsUnreadable() {
        RecognizedPassport passport =
                PassportRecognitionParser.parse(List.of(MRZ_FIRST, MRZ_SECOND, "###", "нечитаемо 12"));

        assertThat(passport.lastName()).isEqualTo("Ivanov");
        assertThat(passport.firstName()).isEqualTo("Ivan");
        assertThat(passport.middleName()).isEqualTo("Ivanovich");
        assertThat(passport.birthDate()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(passport.passportSeries()).isNull();
        assertThat(passport.passportNumber()).isNull();
        assertThat(passport.confident()).isFalse();
    }

    @Test
    void prefersCyrillicTextOverMrzNames() {
        RecognizedPassport passport =
                PassportRecognitionParser.parse(List.of("Фамилия ИВАНОВ", "Имя ИВАН", MRZ_FIRST, MRZ_SECOND));

        assertThat(passport.lastName()).isEqualTo("Иванов");
        assertThat(passport.birthDate()).isEqualTo(LocalDate.of(1990, 1, 1));
    }

    @Test
    void ignoresMrzBirthDateWhenItsCheckDigitDoesNotMatch() {
        String broken = MRZ_SECOND.substring(0, 19) + "7" + MRZ_SECOND.substring(20);

        RecognizedPassport passport = PassportRecognitionParser.parse(List.of(MRZ_FIRST, broken));

        assertThat(passport.lastName()).isEqualTo("Ivanov");
        assertThat(passport.birthDate()).isNull();
    }

    @Test
    void returnsEmptyForGarbage() {
        RecognizedPassport passport =
                PassportRecognitionParser.parse(List.of("###", "", "нет текста", "Серия 12", "Номер 42"));

        assertThat(passport.isEmpty()).isTrue();
        assertThat(passport.confident()).isFalse();
    }

    @Test
    void ignoresImplausibleDateAndShortNumbers() {
        RecognizedPassport passport = PassportRecognitionParser.parse(
                List.of("Фамилия ИВАНОВ", "Имя ИВАН", "Дата рождения 31.02.1990", "Серия 12", "Номер 42"));

        assertThat(passport.birthDate()).isNull();
        assertThat(passport.passportSeries()).isNull();
        assertThat(passport.passportNumber()).isNull();
        assertThat(passport.confident()).isFalse();
    }

    @Test
    void treatsEmptyInputAsNothingRecognized() {
        assertThat(PassportRecognitionParser.parse(List.of()).isEmpty()).isTrue();
        assertThat(PassportRecognitionParser.parse(null).isEmpty()).isTrue();
    }
}
