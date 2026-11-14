import { useQueryClient } from "@tanstack/react-query";
import { Badge, Button, Container, Nav, Navbar } from "react-bootstrap";
import { Link, NavLink, Outlet, useNavigate } from "react-router-dom";
import { useNotifications } from "../api/hooks";
import {
  currentRole,
  keycloak,
  logout,
  ROLE_HOME,
  ROLE_LABEL,
  type AppRole,
} from "../auth/keycloak";
import { useNotificationsRealtime } from "../notifications/notificationsContext";

export interface NavItem {
  to: string;
  label: string;
}

interface AppShellProps {
  nav: NavItem[];
}

export function AppShell({ nav }: AppShellProps) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const role = currentRole();
  const email = (keycloak.tokenParsed as { email?: string } | undefined)?.email ?? "";
  const home = role ? ROLE_HOME[role] : "/";
  const { data: notifications } = useNotifications();
  const { connectionState } = useNotificationsRealtime();
  const unread = notifications?.content.filter((item) => item.readAt == null).length ?? 0;

  const handleLogout = async () => {
    queryClient.clear();
    try {
      await logout();
    } catch {
      keycloak.clearToken();
      navigate("/login", { replace: true });
    }
  };

  return (
    <div className="app-shell">
      <Navbar expand="lg" className="app-navbar" sticky="top">
        <Container fluid="lg">
          <Navbar.Brand as={Link} to={home} className="app-brand">
            <span className="app-brand__mark" aria-hidden="true" />
            Кредитный конвейер
          </Navbar.Brand>
          <Navbar.Toggle aria-controls="app-navbar-nav" />
          <Navbar.Collapse id="app-navbar-nav">
            <Nav className="me-auto app-nav">
              {nav.map((item) => (
                <Nav.Link key={item.to} as={NavLink} to={item.to}>
                  {item.label}
                  {item.to === "/notifications" && unread > 0 ? (
                    <Badge pill bg="danger" className="app-nav__badge">
                      {unread}
                    </Badge>
                  ) : null}
                </Nav.Link>
              ))}
            </Nav>
            <div className="app-user">
              <span
                className={`app-connection app-connection--${connectionState}`}
                title={
                  connectionState === "online"
                    ? "Уведомления приходят в реальном времени"
                    : "Соединение потеряно; данные догружаются через REST"
                }
              >
                <span className="app-connection__dot" aria-hidden="true" />
                {connectionState === "online" ? "онлайн" : "переподключение"}
              </span>
              <div className="app-user__text">
                <span className="app-user__email">{email}</span>
                {role ? <Badge bg="secondary">{ROLE_LABEL[role]}</Badge> : null}
              </div>
              <Button variant="outline-secondary" size="sm" onClick={() => void handleLogout()}>
                Выйти
              </Button>
            </div>
          </Navbar.Collapse>
        </Container>
      </Navbar>

      <main className="app-main">
        <Container fluid="lg">
          <Outlet />
        </Container>
      </main>

      <footer className="app-footer">
        <Container fluid="lg">ВИВТ · курсовая работа · кредитный конвейер</Container>
      </footer>
    </div>
  );
}

const CLIENT_NAV: NavItem[] = [
  { to: "/my/applications", label: "Мои заявки" },
  { to: "/profile", label: "Профиль" },
  { to: "/notifications", label: "Уведомления" },
];

const OFFICER_NAV: NavItem[] = [
  { to: "/officer/applications", label: "Реестр заявок" },
  { to: "/dashboard", label: "Дашборд" },
  { to: "/notifications", label: "Уведомления" },
];

const ADMIN_NAV: NavItem[] = [
  { to: "/admin/users", label: "Пользователи" },
  { to: "/admin/audit", label: "Аудит" },
  { to: "/admin/deliveries", label: "Доставки" },
  { to: "/dashboard", label: "Дашборд" },
  { to: "/notifications", label: "Уведомления" },
];

export function ClientLayout() {
  return <AppShell nav={CLIENT_NAV} />;
}

export function OfficerLayout() {
  return <AppShell nav={OFFICER_NAV} />;
}

export function AdminLayout() {
  return <AppShell nav={ADMIN_NAV} />;
}

const NAV_BY_ROLE: Record<AppRole, NavItem[]> = {
  CLIENT: CLIENT_NAV,
  OFFICER: OFFICER_NAV,
  ADMIN: ADMIN_NAV,
};

/** Общие для всех ролей страницы (уведомления) получают навигацию своей роли. */
export function RoleLayout() {
  const role = currentRole();
  return <AppShell nav={role ? NAV_BY_ROLE[role] : []} />;
}
