using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("AdminUsers")
@doc("Администрирование: справочник учётных записей.")
interface AdminUsers {
  @doc("Справочник учётных записей. Поиск идёт по email, имени и фамилии в Keycloak; недоступность Keycloak — 503 /errors/keycloak-unavailable.")
  @get
  @route("/api/v1/admin/users")
  listUsers(
    @query page?: int32 = 0,
    @query size?: int32 = 20,
    @query search?: string,
  ): Page<UserListItemDto>;

  @doc("Включить или выключить учётную запись, сменить роль через Keycloak Admin API. Недоступность Keycloak — 503 /errors/keycloak-unavailable.")
  @patch
  @route("/api/v1/admin/users/{userId}")
  updateUser(@path userId: int64, @body body: UpdateUserRequest): UserListItemDto;
}

@tag("AdminAudit")
@doc("Администрирование: журнал действий.")
interface AdminAudit {
  @doc("Журнал аудита. Фильтры: период, email пользователя, действие из CHECK-списка.")
  @get
  @route("/api/v1/admin/audit")
  listAudit(
    @query page?: int32 = 0,
    @query size?: int32 = 20,
    @query createdFrom?: plainDate,
    @query createdTo?: plainDate,
    @query actorEmail?: string,
    @query action?: string,
  ): Page<AuditEntryDto>;
}

@tag("AdminDeliveries")
@doc("Администрирование: очередь доставки писем.")
interface AdminDeliveries {
  @doc("Очередь доставки писем. Фильтр по статусу, новые сверху.")
  @get
  @route("/api/v1/admin/deliveries")
  listDeliveries(
    @query page?: int32 = 0,
    @query size?: int32 = 20,
    @query status?: DeliveryStatus,
  ): Page<DeliveryDto>;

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
