using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("Me")
@doc("Текущий пользователь и его профиль.")
interface Me {
  @doc("Кто я: email, роль и связанный профиль. Создаёт строку users при первом входе.")
  @get
  @route("/api/v1/me")
  getMe(): MeDto;

  @doc("Создать или обновить профиль клиента.")
  @put
  @route("/api/v1/me/profile")
  updateMyProfile(@body body: ClientProfileDto): ClientProfileDto;
}
