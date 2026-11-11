namespace CreditPipeline;

@doc("Запуск подтверждения личности: маска телефона и срок жизни кода.")
model IdentityChallengeDto {
  challengeId: int64;

  @doc("Маска телефона вида +7 *** 45-67.")
  phoneMasked: string;

  @doc("Момент, когда код перестанет действовать.")
  expiresAt: utcDateTime;

  @doc("Когда можно запросить код повторно.")
  resendAvailableAt: utcDateTime;

  attemptsLeft: int32;

  @doc("Код в открытом виде; только при app.sms.mock=true.")
  debugCode?: string;
}

@doc("Ввод одноразового кода из SMS.")
model ConfirmIdentityRequest {
  @doc("Шесть цифр.")
  code: string;
}

@doc("Действующее подтверждение личности.")
model IdentityVerificationDto {
  verifiedAt: utcDateTime;

  @doc("verifiedAt + 15 минут.")
  validUntil: utcDateTime;

  channel: NotificationChannel;
  phoneMasked: string;
}
