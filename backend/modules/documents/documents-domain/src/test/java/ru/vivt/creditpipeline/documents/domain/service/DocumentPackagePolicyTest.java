package ru.vivt.creditpipeline.documents.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

/** Комплектность пакета: паспорт, подтверждение дохода и занятости обязательны. */
class DocumentPackagePolicyTest {

    private final DocumentPackagePolicy policy = new DocumentPackagePolicy();

    @Test
    void packageWithAllRequiredDocumentsIsComplete() {
        List<DocumentType> missing =
                policy.missing(Set.of(DocumentType.PASSPORT, DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF));

        assertThat(missing).isEmpty();
        assertThat(policy.isComplete(
                        Set.of(DocumentType.PASSPORT, DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF)))
                .isTrue();
    }

    @Test
    void missingDocumentsAreReportedInFixedOrder() {
        assertThat(policy.missing(Set.of(DocumentType.PASSPORT)))
                .containsExactly(DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF);
        assertThat(policy.missing(Set.of()))
                .containsExactly(DocumentType.PASSPORT, DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF);
    }

    @Test
    void otherDocumentsDoNotReplaceRequiredOnes() {
        List<DocumentType> missing = policy.missing(Set.of(DocumentType.OTHER));

        assertThat(missing)
                .containsExactly(DocumentType.PASSPORT, DocumentType.INCOME_PROOF, DocumentType.EMPLOYMENT_PROOF);
        assertThat(policy.isComplete(Set.of(DocumentType.OTHER))).isFalse();
    }
}
