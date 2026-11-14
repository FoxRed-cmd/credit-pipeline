package ru.vivt.creditpipeline.identity.api.port;

import java.util.Optional;
import ru.vivt.creditpipeline.identity.api.model.IdentityApplicationState;

/** Чтение заявки для подтверждения личности; реализуется модулем заявок. */
public interface IdentityApplicationView {

    Optional<IdentityApplicationState> find(long applicationId);
}
