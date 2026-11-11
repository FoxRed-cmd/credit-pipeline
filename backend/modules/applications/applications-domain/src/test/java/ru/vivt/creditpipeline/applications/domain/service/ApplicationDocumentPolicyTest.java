package ru.vivt.creditpipeline.applications.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ru.vivt.creditpipeline.applications.domain.model.ApplicationStatus;

/** Политика работы с документами: один источник статусов для карточки и системных переходов. */
class ApplicationDocumentPolicyTest {

    private static final List<ApplicationStatus> UPLOADABLE = List.of(
            ApplicationStatus.DRAFT,
            ApplicationStatus.SUBMITTED,
            ApplicationStatus.DOCUMENT_CHECK,
            ApplicationStatus.NEEDS_DOCUMENTS,
            ApplicationStatus.UNDER_REVIEW);

    private static final List<ApplicationStatus> DELETABLE =
            List.of(ApplicationStatus.DRAFT, ApplicationStatus.NEEDS_DOCUMENTS);

    @ParameterizedTest
    @EnumSource(ApplicationStatus.class)
    void uploadIsAllowedExactlyInTheDocumentWindow(ApplicationStatus status) {
        assertThat(ApplicationDocumentPolicy.canUpload(status)).isEqualTo(UPLOADABLE.contains(status));
    }

    @ParameterizedTest
    @EnumSource(ApplicationStatus.class)
    void deleteIsAllowedOnlyWhileThePackageIsStillDraft(ApplicationStatus status) {
        assertThat(ApplicationDocumentPolicy.canDelete(status)).isEqualTo(DELETABLE.contains(status));
    }

    @Test
    void statusesOutsideTheDocumentWindowRejectBothOperations() {
        assertThat(Stream.of(
                                ApplicationStatus.SCORING,
                                ApplicationStatus.APPROVED,
                                ApplicationStatus.REJECTED,
                                ApplicationStatus.CANCELLED,
                                ApplicationStatus.EXPIRED,
                                ApplicationStatus.CONTRACT_SIGNED,
                                ApplicationStatus.ISSUED)
                        .filter(status -> ApplicationDocumentPolicy.canUpload(status)
                                || ApplicationDocumentPolicy.canDelete(status)))
                .isEmpty();
    }
}
