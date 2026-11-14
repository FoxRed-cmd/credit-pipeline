using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("AdminAccounts")
@doc("Администрирование: справочник учётных записей и журнал аудита.")
interface AdminAccounts {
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
}

@tag("AdminDeliveries")
@doc("Администрирование: очередь доставки писем.")
interface AdminDeliveries {
  @doc("Очередь доставки писем.")
  @get
  @route("/api/v1/admin/deliveries")
  listDeliveries(@query page?: int32 = 0, @query size?: int32 = 20): Page<DeliveryDto>;

  @doc("Повторить доставку. Сбрасывает счётчик попыток. Отправленную доставку повторить нельзя: 409 /errors/delivery-not-retryable, неизвестная — 404 /errors/not-found.")
  @post
  @route("/api/v1/admin/deliveries/{id}/retry")
  retryDelivery(@path id: int64):
    | {
        @statusCode statusCode: 202;
        @body body: DeliveryDto;
      }
    | {
        @statusCode statusCode: 404;
        @body body: ProblemDetail;
      }
    | {
        @statusCode statusCode: 409;
        @body body: ProblemDetail;
      };
}
