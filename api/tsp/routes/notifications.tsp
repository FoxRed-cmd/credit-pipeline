using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("Notifications")
@doc("Личные уведомления пользователя.")
interface Notifications {
  @doc("Список уведомлений, новые сверху.")
  @get
  @route("/api/v1/notifications")
  listNotifications(@query page?: int32 = 0, @query size?: int32 = 20): Page<NotificationDto>;

  @doc("Отметить уведомление прочитанным.")
  @post
  @route("/api/v1/notifications/{id}/read")
  markNotificationRead(@path id: int64): {
    @statusCode statusCode: 204;
  };
}
