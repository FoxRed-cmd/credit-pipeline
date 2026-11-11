using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("ClientProfile")
@doc("Профиль клиента: владелец PUT /me/profile.")
interface ClientProfile {
  @doc("Создать или обновить профиль клиента.")
  @put
  @route("/api/v1/me/profile")
  updateMyProfile(@body body: ClientProfileDto): ClientProfileDto;
}
