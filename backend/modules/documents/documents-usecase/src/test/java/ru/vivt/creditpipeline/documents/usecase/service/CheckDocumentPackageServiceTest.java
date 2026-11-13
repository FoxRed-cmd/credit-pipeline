package ru.vivt.creditpipeline.documents.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.applications.api.model.ApplicationFacts;
import ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow;
import ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView;
import ru.vivt.creditpipeline.documents.api.model.DocumentCheckResult;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;
import ru.vivt.creditpipeline.documents.usecase.port.out.DocumentRepository;

class CheckDocumentPackageServiceTest {

    private final ApplicationDocumentFlow flow = mock(ApplicationDocumentFlow.class);
    private final ApplicationScoringView applications = mock(ApplicationScoringView.class);
    private final DocumentRepository documents = mock(DocumentRepository.class);
    private final CheckDocumentPackageService service = new CheckDocumentPackageService(flow, applications, documents);

    @Test
    void repeatedCheckAfterCommitReturnsCurrentStateWithoutSecondTransition() {
        when(applications.findById(1)).thenReturn(Optional.of(facts("SCORING")));

        assertThat(service.check(1)).isEqualTo(DocumentCheckResult.COMPLETE);

        verifyNoInteractions(flow);
    }

    @Test
    void waitingForDocumentsIsAlsoIdempotent() {
        when(applications.findById(1)).thenReturn(Optional.of(facts("NEEDS_DOCUMENTS")));

        assertThat(service.check(1)).isEqualTo(DocumentCheckResult.NEEDS_DOCUMENTS);

        verifyNoInteractions(flow);
    }

    @Test
    void documentCheckFinishesAndReturnsNeedsDocumentsWithMissingTypes() {
        when(applications.findById(1))
                .thenReturn(Optional.of(facts("DOCUMENT_CHECK")), Optional.of(facts("NEEDS_DOCUMENTS")));
        when(documents.findDocTypes(1)).thenReturn(Set.of(DocumentType.PASSPORT));

        assertThat(service.check(1)).isEqualTo(DocumentCheckResult.NEEDS_DOCUMENTS);

        verify(flow).finishDocumentCheck(1, List.of("INCOME_PROOF", "EMPLOYMENT_PROOF"));
    }

    @Test
    void documentCheckFinishesAndReturnsCompleteWhenPackageIsFull() {
        when(applications.findById(1)).thenReturn(Optional.of(facts("DOCUMENT_CHECK")), Optional.of(facts("SCORING")));
        when(documents.findDocTypes(1))
                .thenReturn(Set.of(DocumentType.PASSPORT, DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF));

        assertThat(service.check(1)).isEqualTo(DocumentCheckResult.COMPLETE);

        verify(flow).finishDocumentCheck(1, List.of());
    }

    private static ApplicationFacts facts(String status) {
        return new ApplicationFacts(
                1, 10, BigDecimal.TEN, 12, status, null, OffsetDateTime.parse("2026-11-14T00:00:00Z"));
    }
}
