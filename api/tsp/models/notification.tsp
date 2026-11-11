namespace CreditPipeline;

@doc("Уведомление пользователю.")
model NotificationDto {
  id: int64;
  type: NotificationType;
  subject: string;
  body: string;
  applicationId?: int64;
  readAt?: utcDateTime;
  createdAt: utcDateTime;
}

@doc("Доставка уведомления по внешнему каналу.")
model DeliveryDto {
  id: int64;
  notificationId: int64;
  channel: NotificationChannel;
  status: DeliveryStatus;
  attempts: int32;
  nextAttemptAt: utcDateTime;
  lastError?: string;
  sentAt?: utcDateTime;
}
