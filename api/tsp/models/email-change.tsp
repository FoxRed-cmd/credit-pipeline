namespace CreditPipeline;

@doc("Смена почты: до подтверждения по ссылке действует прежний адрес (ADR 0023).")
model PendingEmailDto {
  @doc("Новый адрес, который ждёт подтверждения по ссылке из письма.")
  newEmail: string;

  @doc("Когда запросили смену адреса.")
  requestedAt: utcDateTime;

  @doc("До какого момента действует ссылка из письма.")
  expiresAt: utcDateTime;
}

@doc("Запрос на смену почты: требует свежего повторного входа.")
model RequestEmailChangeRequest {
  @doc("Новый адрес почты — он же будущий логин.")
  newEmail: string;
}

@doc("Токен из ссылки в письме на новый адрес.")
model ConfirmEmailRequest {
  @doc("Одноразовый токен; в базе хранится только его хеш.")
  token: string;
}

@doc("Подтверждённая смена почты.")
model EmailChangeConfirmationDto {
  @doc("Адрес, который теперь действует и служит логином.")
  email: string;
}
