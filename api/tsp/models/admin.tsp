namespace CreditPipeline;

@doc("Учётная запись в справочнике администратора.")
model UserListItemDto {
  id: int64;
  email: string;
  role: Role;
  enabled: boolean;
  fullName?: string;
  createdAt: utcDateTime;
}

@doc("Изменение учётной записи; выполняется через Keycloak Admin API.")
model UpdateUserRequest {
  enabled?: boolean;
  role?: Role;
}

@doc("Запись журнала аудита.")
model AuditEntryDto {
  id: int64;
  actorEmail?: string;
  action: string;
  entityType: string;
  entityId?: int64;
  details: Record<unknown>;
  createdAt: utcDateTime;
}
