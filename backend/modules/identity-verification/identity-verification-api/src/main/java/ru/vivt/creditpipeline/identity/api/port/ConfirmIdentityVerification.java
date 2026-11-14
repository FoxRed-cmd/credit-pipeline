package ru.vivt.creditpipeline.identity.api.port;

import ru.vivt.creditpipeline.identity.api.model.IdentityVerificationResult;

/** Ввод одноразового кода из SMS. */
public interface ConfirmIdentityVerification {

    IdentityVerificationResult confirm(long applicationId, String code, String ip);
}
