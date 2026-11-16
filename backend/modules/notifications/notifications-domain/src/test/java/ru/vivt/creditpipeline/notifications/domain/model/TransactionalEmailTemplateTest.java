package ru.vivt.creditpipeline.notifications.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Тема и файл шаблона — свойства самого письма: рендерер не держит второй {@code switch},
 * а новый шаблон нельзя добавить без обоих значений.
 */
class TransactionalEmailTemplateTest {

    @Test
    void everyTemplateHasItsOwnSubjectAndFile() {
        assertThat(TransactionalEmailTemplate.values()).allSatisfy(template -> {
            assertThat(template.subject()).as("тема письма %s", template).isNotBlank();
            assertThat(template.fileName()).as("файл шаблона %s", template).isNotBlank();
        });

        Set<String> files = Arrays.stream(TransactionalEmailTemplate.values())
                .map(TransactionalEmailTemplate::fileName)
                .collect(Collectors.toSet());
        assertThat(files).hasSameSizeAs(TransactionalEmailTemplate.values());
    }
}
