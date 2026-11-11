using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("Admin")
@doc("Администрирование: пользователи, аудит и доставки писем.")
interface Admin {
  @doc("Справочник учётных записей.")
  @get
  @route("/api/v1/admin/users")
  listUsers(@query page?: int32 = 0, @query size?: int32 = 20): Page<UserListItemDto>;

  @doc("Включить или выключить учётную запись, сменить роль через Keycloak Admin API.")
  @patch
  @route("/api/v1/admin/users/{userId}")
  updateUser(@path userId: int64, @body body: UpdateUserRequest): UserListItemDto;

  @doc("Журнал аудита.")
  @get
  @route("/api/v1/admin/audit")
  listAudit(@query page?: int32 = 0, @query size?: int32 = 20): Page<AuditEntryDto>;

  @doc("Очередь доставки писем.")
  @get
  @route("/api/v1/admin/deliveries")
  listDeliveries(@query page?: int32 = 0, @query size?: int32 = 20): Page<DeliveryDto>;

  @doc("Повторить доставку. Сбрасывает счётчик попыток.")
  @post
  @route("/api/v1/admin/deliveries/{id}/retry")
  retryDelivery(@path id: int64): {
    @statusCode statusCode: 202;
    @body body: DeliveryDto;
  };
}
