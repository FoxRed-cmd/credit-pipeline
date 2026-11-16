package ru.vivt.creditpipeline.documents.domain.service;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ru.vivt.creditpipeline.documents.domain.model.RecognizedPassport;

/**
 * Разбирает текст, который OCR прочитал со скана паспорта, в поля профиля.
 *
 * <p>Два источника: подписи на странице («Фамилия», «Имя», «Дата рождения», «Серия»,
 * «Номер») и машиночитаемая зона TD3 (две строки по 44 символа, {@code P<RUS…}). MRZ
 * надёжнее подписей, поэтому заполняет то, чего в тексте нет; но не перетирает кириллицу
 * латиницей, если подписи прочитались. Дата рождения из MRZ принимается только при
 * совпадении контрольной цифры.
 *
 * <p>Нормализация: ФИО в регистр «Фамилия Имя Отчество», дата {@code dd.MM.yyyy} →
 * {@link LocalDate}, серия и номер — только цифры. Нечитаемое поле остаётся {@code null}.
 */
public final class PassportRecognitionParser {

    private static final Pattern MRZ_FIRST = Pattern.compile("^P[A-Z<][A-Z]{3}[A-Z<]{39}$");
    private static final Pattern MRZ_OTHER = Pattern.compile("^[A-Z0-9<]{44}$");
    private static final Pattern NEXT_LABEL = Pattern.compile(
            "(?iu)(?<!\\p{IsAlphabetic})(?:имя|отчество|фамилия|дата|пол|серия|номер|выдан|код)(?!\\p{IsAlphabetic})");
    private static final Pattern LAST_NAME_LABEL = Pattern.compile("(?iu)фамили\\p{IsAlphabetic}{0,3}\\s*[:.]?\\s*");
    private static final Pattern FIRST_NAME_LABEL = Pattern.compile("(?iu)(?<!\\p{IsAlphabetic})имя\\s*[:.]?\\s*");
    private static final Pattern MIDDLE_NAME_LABEL = Pattern.compile("(?iu)отчество\\s*[:.]?\\s*");
    private static final Pattern BIRTH_DATE_LABEL = Pattern.compile("(?iu)рождени\\p{IsAlphabetic}{0,3}");
    private static final Pattern DATE =
            Pattern.compile("(\\d{1,2})\\s*[.,/;\\-]\\s*(\\d{1,2})\\s*[.,/;\\-]\\s*(\\d{4})");
    private static final Pattern SERIES_LABEL = Pattern.compile("(?iu)серия\\s*[:№.]?\\s*");
    private static final Pattern NUMBER_LABEL = Pattern.compile("(?iu)номер\\s*[:№.]?\\s*");

    private PassportRecognitionParser() {}

    /** @param lines строки текста сверху вниз; {@code null} и пустые строки допустимы */
    public static RecognizedPassport parse(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return RecognizedPassport.EMPTY;
        }
        List<String> cleaned = new ArrayList<>();
        for (String line : lines) {
            if (line != null && !line.isBlank()) {
                cleaned.add(squeeze(line));
            }
        }
        return merge(readText(cleaned), readMrz(cleaned));
    }

    private static RecognizedPassport readText(List<String> lines) {
        String lastName = null;
        String firstName = null;
        String middleName = null;
        LocalDate birthDate = null;
        String series = null;
        String number = null;

        for (String line : lines) {
            if (lastName == null) {
                lastName = nameLabeled(line, LAST_NAME_LABEL);
            }
            if (firstName == null) {
                firstName = nameLabeled(line, FIRST_NAME_LABEL);
            }
            if (middleName == null) {
                middleName = nameLabeled(line, MIDDLE_NAME_LABEL);
            }
            if (birthDate == null && BIRTH_DATE_LABEL.matcher(line).find()) {
                birthDate = date(line);
            }
            if (SERIES_LABEL.matcher(line).find()) {
                String digits = digitsAfter(line, SERIES_LABEL);
                if (digits.length() == 10) {
                    series = series == null ? digits.substring(0, 4) : series;
                    number = number == null ? digits.substring(4) : number;
                } else if (digits.length() == 4) {
                    series = series == null ? digits : series;
                }
            }
            if (number == null && NUMBER_LABEL.matcher(line).find()) {
                String digits = digitsAfter(line, NUMBER_LABEL);
                if (digits.length() == 6) {
                    number = digits;
                }
            }
        }
        return new RecognizedPassport(lastName, firstName, middleName, birthDate, series, number);
    }

    private static RecognizedPassport readMrz(List<String> lines) {
        for (int index = 0; index + 1 < lines.size(); index++) {
            String first = mrzLine(lines.get(index));
            if (!MRZ_FIRST.matcher(first).matches()) {
                continue;
            }
            for (int next = index + 1; next < Math.min(index + 3, lines.size()); next++) {
                String second = mrzLine(lines.get(next));
                if (!MRZ_OTHER.matcher(second).matches()) {
                    continue;
                }
                int birthCheck = Character.digit(second.charAt(19), 10);
                LocalDate birthDate =
                        birthCheck == checkDigit(second.substring(13, 19)) ? mrzDate(second.substring(13, 19)) : null;
                String[] given = mrzGivenNames(first);
                String middleName = given.length > 1
                        ? mrzName(String.join(" ", List.of(given).subList(1, given.length)))
                        : null;
                return new RecognizedPassport(
                        mrzName(mrzSurname(first)),
                        given.length > 0 ? mrzName(given[0]) : null,
                        middleName,
                        birthDate,
                        null,
                        null);
            }
        }
        return RecognizedPassport.EMPTY;
    }

    /** MRZ называется «P<ISS» + фамилия, затем {@code <<} и имена через {@code <}. */
    private static String mrzSurname(String firstLine) {
        String body = firstLine.substring(5);
        int separator = body.indexOf("<<");
        return separator >= 0 ? body.substring(0, separator) : body;
    }

    private static String[] mrzGivenNames(String firstLine) {
        String body = firstLine.substring(5);
        int separator = body.indexOf("<<");
        if (separator < 0) {
            return new String[0];
        }
        String given = body.substring(separator + 2);
        List<String> names = new ArrayList<>();
        for (String part : given.split("<")) {
            if (!part.isBlank()) {
                names.add(part);
            }
        }
        return names.toArray(new String[0]);
    }

    private static RecognizedPassport merge(RecognizedPassport text, RecognizedPassport mrz) {
        return new RecognizedPassport(
                firstNonNull(text.lastName(), mrz.lastName()),
                firstNonNull(text.firstName(), mrz.firstName()),
                firstNonNull(text.middleName(), mrz.middleName()),
                firstNonNull(text.birthDate(), mrz.birthDate()),
                firstNonNull(text.passportSeries(), mrz.passportSeries()),
                firstNonNull(text.passportNumber(), mrz.passportNumber()));
    }

    private static String nameLabeled(String line, Pattern label) {
        Matcher matcher = label.matcher(line);
        if (!matcher.find()) {
            return null;
        }
        String tail = line.substring(matcher.end());
        Matcher next = NEXT_LABEL.matcher(tail);
        return normalizeName(next.find() ? tail.substring(0, next.start()) : tail);
    }

    private static String normalizeName(String raw) {
        if (raw == null) {
            return null;
        }
        String letters = raw.replaceAll("[^\\p{IsAlphabetic}\\s'\\-]", " ").trim();
        letters = squeeze(letters);
        if (letters.isEmpty() || letters.length() > 60 || !letters.chars().anyMatch(Character::isAlphabetic)) {
            return null;
        }
        StringBuilder result = new StringBuilder(letters.length());
        boolean startOfWord = true;
        for (char symbol : letters.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isAlphabetic(symbol)) {
                result.append(startOfWord ? Character.toUpperCase(symbol) : symbol);
                startOfWord = false;
            } else {
                result.append(symbol);
                startOfWord = symbol != '\'';
            }
        }
        return result.toString();
    }

    private static String mrzName(String raw) {
        return raw == null ? null : normalizeName(raw.replace('<', ' '));
    }

    private static LocalDate date(String line) {
        Matcher matcher = DATE.matcher(line);
        if (!matcher.find()) {
            return null;
        }
        try {
            int day = Integer.parseInt(matcher.group(1));
            int month = Integer.parseInt(matcher.group(2));
            int year = Integer.parseInt(matcher.group(3));
            return plausible(LocalDate.of(year, month, day));
        } catch (DateTimeException | NumberFormatException exception) {
            return null;
        }
    }

    private static LocalDate mrzDate(String digits) {
        try {
            int year = Integer.parseInt(digits.substring(0, 2));
            int month = Integer.parseInt(digits.substring(2, 4));
            int day = Integer.parseInt(digits.substring(4, 6));
            // В паспорте дата рождения всегда в прошлом: 30–99 — прошлый век, 00–29 — текущий.
            return plausible(LocalDate.of(year < 30 ? 2000 + year : 1900 + year, month, day));
        } catch (DateTimeException | NumberFormatException exception) {
            return null;
        }
    }

    private static LocalDate plausible(LocalDate date) {
        return date.getYear() >= 1900 && date.getYear() <= 2099 ? date : null;
    }

    private static int checkDigit(String digits) {
        int[] weights = {7, 3, 1};
        int sum = 0;
        for (int index = 0; index < digits.length(); index++) {
            char symbol = digits.charAt(index);
            int value = symbol == '<' ? 0 : Character.digit(symbol, 10);
            if (value < 0) {
                return -1;
            }
            sum += value * weights[index % weights.length];
        }
        return sum % 10;
    }

    private static String digitsAfter(String line, Pattern label) {
        Matcher matcher = label.matcher(line);
        if (!matcher.find()) {
            return "";
        }
        return line.substring(matcher.end()).replaceAll("\\D", "");
    }

    private static String mrzLine(String line) {
        return squeeze(line).replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private static String squeeze(String value) {
        return value.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    private static <T> T firstNonNull(T preferred, T fallback) {
        return preferred != null ? preferred : fallback;
    }
}
