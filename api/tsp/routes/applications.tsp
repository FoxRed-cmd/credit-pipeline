using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("Applications")
@doc("Заявки, анкета заёмщика, скоринг, решение, подписание и отказ.")
interface Applications {
  @doc("""
    Реестр заявок. По умолчанию сотрудник видит очередь исключений; scope=all — полный
    реестр. Фильтры: набор статусов, период создания, фамилия клиента, способ решения.
    """)
  @get
  @route("/api/v1/applications")
  listApplications(
    @query page?: int32 = 0,
    @query size?: int32 = 20,
    @query sort?: string = "createdAt,desc",
    @query scope?: "exceptions" | "all" = "exceptions",
    @query status?: ApplicationStatus[],
    @query createdFrom?: plainDate,
    @query createdTo?: plainDate,
    @query clientName?: string,
    @query mode?: DecisionMode,
  ): Page<ApplicationListItemDto>;

  @doc("Создать черновик заявки. Требует заполненного профиля клиента.")
  @post
  @route("/api/v1/applications")
  createApplication(@body body: CreateApplicationRequest): {
    @statusCode statusCode: 201;
    @body body: ApplicationDto;
  };

  @doc("Карточка заявки: клиент, анкета, скоринг, решение, договор, документы, история.")
  @get
  @route("/api/v1/applications/{id}")
  getApplication(@path id: int64): ApplicationCardDto;

  @doc("Изменить черновик заявки.")
  @patch
  @route("/api/v1/applications/{id}")
  updateApplication(@path id: int64, @body body: UpdateApplicationRequest): ApplicationDto;

  @doc("Заполнить или изменить анкету заёмщика. Доступно только в DRAFT.")
  @put
  @route("/api/v1/applications/{id}/profile")
  upsertBorrowerProfile(
    @path id: int64,
    @body body: UpsertBorrowerProfileRequest,
  ): BorrowerProfileDto;

  @doc("Отправить заявку и запустить конвейер. Ответ 202: карточка в SUBMITTED, дальше статус приходит по WebSocket.")
  @post
  @route("/api/v1/applications/{id}/submit")
  submitApplication(@path id: int64): {
    @statusCode statusCode: 202;
    @body body: ApplicationDto;
  };

  @doc("Запросить у клиента дополнительные документы. Только в UNDER_REVIEW.")
  @post
  @route("/api/v1/applications/{id}/request-documents")
  requestDocuments(@path id: int64, @body body: RequestDocumentsRequest): ApplicationDto;

  @doc("Пересчитать скоринг. Только в UNDER_REVIEW.")
  @post
  @route("/api/v1/applications/{id}/scoring")
  rerunScoring(@path id: int64): ScoringResultDto;

  @doc("Вынести кредитное решение. Только в UNDER_REVIEW.")
  @post
  @route("/api/v1/applications/{id}/decision")
  makeDecision(@path id: int64, @body body: DecisionRequest): DecisionDto;

  @doc("Подписать договор. Требует действующего подтверждения личности; выдача происходит автоматически.")
  @post
  @route("/api/v1/applications/{id}/sign")
  signContract(@path id: int64): ContractDto;

  @doc("Аварийная выдача кредита специалистом или администратором.")
  @post
  @route("/api/v1/applications/{id}/issue")
  issueApplication(@path id: int64): ApplicationDto;

  @doc("Отказ клиента от одобренного предложения.")
  @post
  @route("/api/v1/applications/{id}/decline")
  declineApplication(@path id: int64, @body body: DeclineApplicationRequest): ApplicationDto;

  @doc("Начать подтверждение личности перед подписанием.")
  @post
  @route("/api/v1/applications/{id}/identity-verification/start")
  startIdentityVerification(@path id: int64): IdentityChallengeDto;

  @doc("Подтвердить личность одноразовым кодом из SMS.")
  @post
  @route("/api/v1/applications/{id}/identity-verification/confirm")
  confirmIdentityVerification(
    @path id: int64,
    @body body: ConfirmIdentityRequest,
  ): IdentityVerificationDto;
}
