using TypeSpec.Http;
using TypeSpec.OpenAPI;

namespace CreditPipeline;

@tag("Contract")
@doc("PDF договора и график платежей.")
interface Contract {
  @doc("Скачать договор в PDF. График платежей вычисляется из условий договора.")
  @get
  @route("/api/v1/applications/{id}/contract/pdf")
  getContractPdf(@path id: int64): {
    @header contentType: "application/pdf";
    @body body: bytes;
  };
}
