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

  @doc("Тип письма из уведомления.")
  notificationType: NotificationType;

  @doc("Адрес получателя из справочника учётных записей; пусто, если учётная запись недоступна.")
  recipientEmail?: string;

  channel: NotificationChannel;
  status: DeliveryStatus;
  attempts: int32;
  nextAttemptAt: utcDateTime;
  lastError?: string;
  sentAt?: utcDateTime;
}
