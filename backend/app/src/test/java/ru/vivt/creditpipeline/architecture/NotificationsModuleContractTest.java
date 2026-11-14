package ru.vivt.creditpipeline.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Границы модуля уведомлений: домен без фреймворков, а event-адаптер знает о заявках только
 * через {@code applications-api}. Правила проверяются на собранных JAR-ах и дополнительно
 * падают на фикстуре.
 */
class NotificationsModuleContractTest {

    private final JavaClasses domain =
            new ClassFileImporter().importPackages("ru.vivt.creditpipeline.notifications.domain");

    private final JavaClasses eventAdapter =
            new ClassFileImporter().importPackages("ru.vivt.creditpipeline.notifications.adapter.event");

    @Test
    void domainExposesNotificationAndTypeWithoutFrameworks() {
        List<String> names = domain.stream().map(JavaClass::getName).toList();

        assertThat(names)
                .contains(
                        "ru.vivt.creditpipeline.notifications.domain.model.Notification",
                        "ru.vivt.creditpipeline.notifications.domain.model.NotificationType");
        ArchitectureRules.NOTIFICATIONS_DOMAIN_MUST_BE_FRAMEWORK_FREE.check(domain);
    }

    @Test
    void listenerLivesInEventAdapterAndUsesOnlyApplicationsApi() {
        List<String> names = eventAdapter.stream().map(JavaClass::getName).toList();

        assertThat(names)
                .contains(
                        "ru.vivt.creditpipeline.notifications.adapter.event.DocumentsRequestedListener",
                        "ru.vivt.creditpipeline.notifications.adapter.event.DecisionMadeListener",
                        "ru.vivt.creditpipeline.notifications.adapter.event.ContractReadyListener");
        ArchitectureRules.NOTIFICATIONS_EVENT_ADAPTER_MUST_NOT_USE_APPLICATIONS_INTERNALS.check(eventAdapter);
    }

    @Test
    void eventAdapterRuleFailsWhenAdapterUsesApplicationsUsecase() {
        JavaClasses fixtures = new ClassFileImporter().importPackages("fixtures.notifications.event");

        assertThatThrownBy(() -> ArchitectureRules.notificationsEventAdapterMustNotUseApplicationsInternals(
                                "fixtures.notifications.event..")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.notifications.event.EventUsesApplicationsUsecaseFixture");
    }
}
