import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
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

function BrandMark() {
  return (
    <span className="brand-mark" aria-hidden="true">
      <span />
      <span />
      <span />
      <span />
    </span>
  );
}

function MenuIcon() {
  return (
    <svg className="od-icon" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M4 6h16M4 12h16M4 18h16" />
    </svg>
  );
}

function BellIcon() {
  return (
    <svg className="od-icon" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M18 8a6 6 0 1 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9" />
      <path d="M13.7 21a2 2 0 0 1-3.4 0" />
    </svg>
  );
}

function ExitIcon() {
  return (
    <svg className="od-icon od-icon--sm" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
      <path d="m16 17 5-5-5-5M21 12H9" />
    </svg>
  );
}

export function AppShell({ nav }: AppShellProps) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const location = useLocation();
  const role = currentRole();
  const email = (keycloak.tokenParsed as { email?: string } | undefined)?.email ?? "";
  const home = role ? ROLE_HOME[role] : "/";
  const { data: notifications } = useNotifications();
  const { connectionState } = useNotificationsRealtime();
  const [menuOpen, setMenuOpen] = useState(false);
  const unread = notifications?.content.filter((item) => item.readAt == null).length ?? 0;
  const current = [...nav].reverse().find((item) => location.pathname.startsWith(item.to));
  const initials = email ? email.slice(0, 2).toUpperCase() : "КП";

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
    <div className="app">
      <aside className={`sidebar${menuOpen ? " is-open" : ""}`} aria-label="Основная навигация">
        <Link className="sidebar__brand" to={home} onClick={() => setMenuOpen(false)}>
          <BrandMark />
          <span>
            <span className="sidebar__name">Кредитный конвейер</span>
            <span className="sidebar__role">
              {role ? ROLE_LABEL[role] : "Демонстрационный стенд"}
            </span>
          </span>
        </Link>

        <nav className="sidebar__nav">
          <div className="sidebar__group">
            <div className="sidebar__group-label">Разделы</div>
            {nav.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                className="nav-link"
                aria-current={current?.to === item.to ? "page" : undefined}
                onClick={() => setMenuOpen(false)}
              >
                <span className="grow">{item.label}</span>
                {item.to === "/notifications" && unread > 0 ? (
                  <span className="counter">{unread}</span>
                ) : null}
              </NavLink>
            ))}
          </div>
        </nav>

        <div className="sidebar__foot">
          <div className="side-user">
            <span className="avatar" aria-hidden="true">
              {initials}
            </span>
            <span className="grow">
              <span className="side-user__name">{email || "Гость"}</span>
              <span className="side-user__mail">{role ? ROLE_LABEL[role] : "Без роли"}</span>
            </span>
            <button
              type="button"
              className="icon-btn"
              aria-label="Выйти"
              title="Выйти"
              onClick={() => void handleLogout()}
            >
              <ExitIcon />
            </button>
          </div>
        </div>
      </aside>

      <div
        className={`scrim${menuOpen ? " is-open" : ""}`}
        aria-hidden="true"
        onClick={() => setMenuOpen(false)}
      />

      <div className="app__main">
        <header className="topbar">
          <button
            type="button"
            className="icon-btn menu-btn"
            aria-label="Открыть меню"
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen((value) => !value)}
          >
            <MenuIcon />
          </button>
          <div className="topbar__crumbs">
            <Link to={home}>Кредитный конвейер</Link>
            {current ? (
              <>
                <span aria-hidden="true">/</span>
                <span className="topbar__current">{current.label}</span>
              </>
            ) : null}
          </div>
          <div className="topbar__right">
            <span
              className={`conn${connectionState === "online" ? "" : " conn--off"}`}
              title={
                connectionState === "online"
                  ? "Уведомления приходят в реальном времени"
                  : "Соединение потеряно; данные догружаются через REST"
              }
            >
              <span className="conn__dot" aria-hidden="true" />
              {connectionState === "online" ? "онлайн" : "переподключение"}
            </span>
            <Link
              className="icon-btn"
              to="/notifications"
              aria-label={`Уведомления${unread > 0 ? `: ${unread} новых` : ""}`}
              title="Уведомления"
            >
              <BellIcon />
              {unread > 0 ? <span className="topbar__badge">{unread}</span> : null}
            </Link>
          </div>
        </header>

        <main className="content">
          <Outlet />
        </main>

        <footer className="app-footer">ВИВТ · курсовая работа · кредитный конвейер</footer>
      </div>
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
