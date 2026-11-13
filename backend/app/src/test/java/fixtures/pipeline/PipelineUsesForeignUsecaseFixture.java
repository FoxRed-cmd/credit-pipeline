package fixtures.pipeline;

import fixtures.applications.usecase.ForeignUsecaseFixture;

/** Нарушитель: модуль оркестрации заглянул в чужой usecase вместо его api. */
public class PipelineUsesForeignUsecaseFixture {

    private ForeignUsecaseFixture foreign;
}
