import "@typespec/http";
import "@typespec/openapi";

import "./models/common.tsp";
import "./models/me.tsp";
import "./models/email-change.tsp";
import "./models/application.tsp";
import "./models/scoring.tsp";
import "./models/decision.tsp";
import "./models/identity.tsp";
import "./models/document.tsp";
import "./models/notification.tsp";
import "./models/admin.tsp";
import "./models/dashboard.tsp";

import "./routes/me.tsp";
import "./routes/email-confirmation.tsp";
import "./routes/client-profile.tsp";
import "./routes/applications.tsp";
import "./routes/documents.tsp";
import "./routes/contract.tsp";
import "./routes/dashboard.tsp";
import "./routes/notifications.tsp";
import "./routes/admin.tsp";

using TypeSpec.Http;
using TypeSpec.OpenAPI;

@useAuth(BearerAuth)
@service(#{ title: "Credit Pipeline API" })
@info(#{ version: "1.0.0" })
namespace CreditPipeline;
