using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("EmailConfirmation")
@doc("Публичное подтверждение смены почты по ссылке из письма.")
interface EmailConfirmation {
  @doc("Подтверждает новый адрес без входа в систему: ссылка одноразовая и живёт 24 часа.")
  @post
  @route("/api/v1/auth/email/confirm")
  confirmEmail(@body body: ConfirmEmailRequest): EmailChangeConfirmationDto;
}
