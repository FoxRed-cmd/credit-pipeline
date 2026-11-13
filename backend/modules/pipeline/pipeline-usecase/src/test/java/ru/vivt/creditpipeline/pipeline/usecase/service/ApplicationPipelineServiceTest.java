package ru.vivt.creditpipeline.pipeline.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import ru.vivt.creditpipeline.pipeline.api.workflow.ApplicationWorkflowInput;
import ru.vivt.creditpipeline.pipeline.api.workflow.WorkflowSignals;
import ru.vivt.creditpipeline.pipeline.usecase.model.PipelineExecution;
import ru.vivt.creditpipeline.pipeline.usecase.port.out.ApplicationWorkflowGateway;

class ApplicationPipelineServiceTest {

    private final ApplicationWorkflowGateway gateway = mock(ApplicationWorkflowGateway.class);
    private final ApplicationPipelineService service = new ApplicationPipelineService(gateway);

    @Test
    void startUsesFixedApplicationWorkflowId() {
        assertThat(service.start(42)).isEqualTo("application-42");

        verify(gateway).start("application-42", new ApplicationWorkflowInput(42));
    }

    @Test
    void signSendsSignalToTheSameWorkflowId() {
        service.sign(42);

        verify(gateway).signal("application-42", WorkflowSignals.SIGN);
    }

    @Test
    void signalWithStartUsesTheSameWorkflowId() {
        assertThat(service.signalWithStart(42)).isEqualTo("application-42");

        verify(gateway).signalWithStart("application-42", new ApplicationWorkflowInput(42), WorkflowSignals.SIGN);
    }

    @Test
    void executionReadsStateFromTheGateway() {
        PipelineExecution running = PipelineExecution.running();
        when(gateway.execution("application-42")).thenReturn(running);

        assertThat(service.execution(42)).isSameAs(running);
    }
}
