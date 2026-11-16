import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Route, Routes } from "react-router-dom";
import { ALL_ROLES } from "./auth/keycloak";
import { RequireRole } from "./components/RequireRole";
import { AdminLayout, ClientLayout, OfficerLayout, RoleLayout } from "./layouts/AppShell";
import { NotificationsProvider } from "./notifications/NotificationsProvider";
import { ForbiddenPage, NotFoundPage } from "./pages/AccessPages";
import { ApplicationCardPage } from "./pages/ApplicationCardPage";
import { CallbackPage } from "./pages/CallbackPage";
import { EmailConfirmPage } from "./pages/EmailConfirmPage";
import { HomeRedirect } from "./pages/HomeRedirect";
import { LoginPage } from "./pages/LoginPage";
import { MyApplicationsPage } from "./pages/MyApplicationsPage";
import { NewApplicationPage } from "./pages/NewApplicationPage";
import { NotificationsPage } from "./pages/NotificationsPage";
import { OfficerApplicationPage } from "./pages/OfficerApplicationPage";
import { OfficerApplicationsPage } from "./pages/OfficerApplicationsPage";
import { AdminDeliveriesPage } from "./pages/AdminDeliveriesPage";
import { AdminAuditPage } from "./pages/AdminAuditPage";
import { AdminUsersPage } from "./pages/AdminUsersPage";
import { DashboardPage } from "./pages/DashboardPage";
import { ProfilePage } from "./pages/ProfilePage";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <NotificationsProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/" element={<HomeRedirect />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/auth/callback" element={<CallbackPage />} />
            {/* Ссылка из письма о смене почты открывается без входа (ADR 0023). */}
            <Route path="/email/confirm" element={<EmailConfirmPage />} />

            <Route
              element={
                <RequireRole roles={["CLIENT"]}>
                  <ClientLayout />
                </RequireRole>
              }
            >
              <Route path="/profile" element={<ProfilePage />} />
              <Route path="/my/applications" element={<MyApplicationsPage />} />
              <Route path="/my/applications/new" element={<NewApplicationPage />} />
              <Route path="/my/applications/:id" element={<ApplicationCardPage />} />
            </Route>

            <Route
              element={
                <RequireRole roles={["OFFICER", "ADMIN"]}>
                  <OfficerLayout />
                </RequireRole>
              }
            >
              <Route path="/officer/applications" element={<OfficerApplicationsPage />} />
              <Route path="/officer/applications/:id" element={<OfficerApplicationPage />} />
            </Route>

            <Route
              element={
                <RequireRole roles={["ADMIN"]}>
                  <AdminLayout />
                </RequireRole>
              }
            >
              <Route path="/admin/users" element={<AdminUsersPage />} />
              <Route path="/admin/audit" element={<AdminAuditPage />} />
              <Route path="/admin/deliveries" element={<AdminDeliveriesPage />} />
            </Route>

            <Route
              element={
                <RequireRole roles={ALL_ROLES}>
                  <RoleLayout />
                </RequireRole>
              }
            >
              <Route path="/notifications" element={<NotificationsPage />} />
              <Route
                path="/dashboard"
                element={
                  <RequireRole roles={["OFFICER", "ADMIN"]}>
                    <DashboardPage />
                  </RequireRole>
                }
              />
            </Route>

            <Route path="/403" element={<ForbiddenPage />} />
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </BrowserRouter>
      </NotificationsProvider>
    </QueryClientProvider>
  );
}
