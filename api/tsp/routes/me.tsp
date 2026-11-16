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

  @doc("Запросить смену почты: требует свежего входа и присылает ссылку на новый адрес.")
  @post
  @route("/api/v1/me/email")
  requestEmailChange(@body body: RequestEmailChangeRequest): {
    @statusCode statusCode: 202;
    @body body: PendingEmailDto;
  };

  @doc("Отменить ожидающую смену почты; активное ожидание у пользователя одно.")
  @delete
  @route("/api/v1/me/email")
  cancelEmailChange(): {
    @statusCode statusCode: 204;
  };
}
