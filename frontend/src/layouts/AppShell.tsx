import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useMe, useNotifications } from "../api/hooks";
import {
  currentRole,
  keycloak,
  logout,
  ROLE_HOME,
  ROLE_LABEL,
  type AppRole,
} from "../auth/keycloak";
import { BrandMark } from "../components/BrandMark";
import { Icon, type IconName } from "../components/Icon";
import { formatInitials } from "../format";
import { useNotificationsRealtime } from "../notifications/notificationsContext";
import { ClientCrumbContext } from "./ClientCrumbContext";
import { OfficerCrumbContext } from "./OfficerCrumbContext";

export interface NavItem {
  to: string;
  label: string;
  icon?: IconName;
  group?: string;
}

interface AppShellProps {
  nav: NavItem[];
}

interface Claims {
  email?: string;
  name?: string;
  given_name?: string;
  family_name?: string;
}

function readClaims(): Claims {
  return (keycloak.tokenParsed ?? {}) as Claims;
}

function displayNameOf(claims: Claims): string {
  const full = [claims.given_name, claims.family_name].filter(Boolean).join(" ");
  return claims.name?.trim() || full || claims.email || "Гость";
}

interface PersonName {
  lastName: string;
  firstName: string;
}

/** Имя из `/me`: у клиента — профиль банка, у сотрудника — строка `employees`. */
function profileNameOf(profile: PersonName | undefined): string | undefined {
  if (!profile) {
    return undefined;
  }
  const full = [profile.lastName, profile.firstName].filter(Boolean).join(" ").trim();
  return full || undefined;
}

interface Crumb {
  label: string;
  to?: string;
}

/** Хлебные крошки клиента: раздел и текущая страница, как в прототипе. */
function clientCrumbs(pathname: string, detail?: string): { section?: Crumb; current: string } {
  const applications: Crumb = { label: "Мои заявки", to: "/my/applications" };
  if (pathname === "/my/applications/new") {
    return { section: applications, current: "Новая заявка" };
  }
  if (/^\/my\/applications\/[^/]+/.test(pathname)) {
    return { section: applications, current: detail || "Заявка" };
  }
  if (pathname === "/my/applications") {
    return { current: applications.label };
  }
  if (pathname.startsWith("/profile")) {
    return { current: "Профиль" };
  }
  if (pathname.startsWith("/notifications")) {
    return { current: "Уведомления" };
  }
  return { current: "" };
}

/** Хлебные крошки администратора: разделы админки и общий для ролей реестр заявок. */
function adminCrumbs(pathname: string, detail?: string): { section?: Crumb; current: string } {
  if (pathname.startsWith("/officer/")) {
    return officerCrumbs(pathname, detail);
  }
  if (pathname.startsWith("/admin/users")) {
    return { current: "Пользователи" };
  }
  if (pathname.startsWith("/admin/audit")) {
    return { current: "Журнал аудита" };
  }
  if (pathname.startsWith("/admin/deliveries")) {
    return { current: "Доставки писем" };
  }
  if (pathname.startsWith("/dashboard")) {
    return { current: "Дашборд" };
  }
  if (pathname.startsWith("/notifications")) {
    return { current: "Уведомления" };
  }
  return { current: "" };
}

/** Хлебные крошки специалиста: реестр и рабочее место, как в прототипе. */
function officerCrumbs(pathname: string, detail?: string): { section?: Crumb; current: string } {
  const registry: Crumb = { label: "Реестр заявок", to: "/officer/applications" };
  if (/^\/officer\/applications\/[^/]+/.test(pathname)) {
    return { section: registry, current: detail || "Заявка" };
  }
  if (pathname === "/officer/applications") {
    return { current: registry.label };
  }
  if (pathname.startsWith("/dashboard")) {
    return { current: "Дашборд" };
  }
  if (pathname.startsWith("/notifications")) {
    return { current: "Уведомления" };
  }
  return { current: "" };
}

function groupedNav(nav: NavItem[]): Array<{ label: string; items: NavItem[] }> {
  const groups: Array<{ label: string; items: NavItem[] }> = [];
  for (const item of nav) {
    const label = item.group ?? "Разделы";
    const group = groups.find((candidate) => candidate.label === label);
    if (group) {
      group.items.push(item);
    } else {
      groups.push({ label, items: [item] });
    }
  }
  return groups;
}

function NavItemLink({
  item,
  current,
  unread,
  onNavigate,
}: {
  item: NavItem;
  current: boolean;
  unread: number;
  onNavigate: () => void;
}) {
  return (
    <NavLink
      to={item.to}
      className="nav-link"
      aria-current={current ? "page" : undefined}
      onClick={onNavigate}
    >
      {item.icon ? <Icon name={item.icon} /> : null}
      <span className="grow">{item.label}</span>
      {item.to === "/notifications" && unread > 0 ? (
        <span className="counter">{unread}</span>
      ) : null}
    </NavLink>
  );
}

export function AppShell({ nav }: AppShellProps) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const location = useLocation();
  const role = currentRole();
  const claims = readClaims();
  const claimsEmail = claims.email ?? "";
  const home = role ? ROLE_HOME[role] : "/";
  const { data: me } = useMe();
  const { data: notifications } = useNotifications();
  const { connectionState } = useNotificationsRealtime();
  const [menuOpen, setMenuOpen] = useState(false);
  const [clientDetail, setClientDetail] = useState<string | undefined>(undefined);
  const [officerDetail, setOfficerDetail] = useState<string | undefined>(undefined);
  const unread = notifications?.content.filter((item) => item.readAt == null).length ?? 0;
  const current = [...nav].reverse().find((item) => location.pathname.startsWith(item.to));
  const isClient = role === "CLIENT";
  const isOfficer = role === "OFFICER";
  const displayName = role
    ? profileNameOf(me?.clientProfile ?? me?.employeeProfile) || displayNameOf(claims)
    : "Гость";
  const initials = formatInitials(displayName);
  const trail = isClient
    ? clientCrumbs(location.pathname, clientDetail)
    : isOfficer
      ? officerCrumbs(location.pathname, officerDetail)
      : adminCrumbs(location.pathname, officerDetail);
  const roleLabel = role ? ROLE_LABEL[role] : "";
  const sideMail = me?.email?.trim() || claimsEmail || roleLabel || "Без роли";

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
            <span className="sidebar__role">{role ? roleLabel : "Демонстрационный стенд"}</span>
          </span>
        </Link>

        <nav className="sidebar__nav">
          {groupedNav(nav).map((group) => (
            <div className="sidebar__group" key={group.label}>
              <div className="sidebar__group-label">{group.label}</div>
              {group.items.map((item) => (
                <NavItemLink
                  key={item.to}
                  item={item}
                  current={current?.to === item.to}
                  unread={unread}
                  onNavigate={() => setMenuOpen(false)}
                />
              ))}
            </div>
          ))}
        </nav>

        <div className="sidebar__foot">
          <div className="side-user">
            <span className="avatar" aria-hidden="true">
              {initials}
            </span>
            <span className="grow">
              <span className="side-user__name">{displayName}</span>
              <span className="side-user__mail">{sideMail}</span>
            </span>
            <button
              type="button"
              className="icon-btn"
              aria-label="Выйти"
              title="Выйти"
              onClick={() => void handleLogout()}
            >
              <Icon name="logout" />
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
            <Icon name="menu" />
          </button>
          <div className="topbar__crumbs">
            {trail.section ? (
              <>
                <Link to={trail.section.to ?? "/"}>{trail.section.label}</Link>
                <Icon name="chevron-right" size="sm" />
              </>
            ) : null}
            <span className="topbar__current">{trail.current}</span>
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
              <Icon name="bell" />
              {unread > 0 ? <span className="topbar__badge">{unread}</span> : null}
            </Link>
          </div>
        </header>

        <main className="content">
          {isClient ? (
            <ClientCrumbContext.Provider value={setClientDetail}>
              <Outlet />
            </ClientCrumbContext.Provider>
          ) : isOfficer || role === "ADMIN" ? (
            <OfficerCrumbContext.Provider value={setOfficerDetail}>
              <Outlet />
            </OfficerCrumbContext.Provider>
          ) : (
            <Outlet />
          )}
        </main>

        {isClient ? null : (
          <footer className="app-footer">ВИВТ · курсовая работа · кредитный конвейер</footer>
        )}
      </div>
    </div>
  );
}

const CLIENT_NAV: NavItem[] = [
  { to: "/profile", label: "Профиль", icon: "user", group: "Работа с заявками" },
  { to: "/my/applications", label: "Мои заявки", icon: "list", group: "Работа с заявками" },
  { to: "/notifications", label: "Уведомления", icon: "bell", group: "Сервис" },
];

const OFFICER_NAV: NavItem[] = [
  { to: "/dashboard", label: "Дашборд", icon: "grid", group: "Операционная работа" },
  {
    to: "/officer/applications",
    label: "Реестр заявок",
    icon: "list",
    group: "Операционная работа",
  },
  { to: "/notifications", label: "Уведомления", icon: "bell", group: "Сервис" },
];

const ADMIN_NAV: NavItem[] = [
  { to: "/dashboard", label: "Дашборд", icon: "grid", group: "Операционная работа" },
  {
    to: "/officer/applications",
    label: "Реестр заявок",
    icon: "list",
    group: "Операционная работа",
  },
  { to: "/admin/users", label: "Пользователи", icon: "users", group: "Администрирование" },
  { to: "/admin/audit", label: "Журнал аудита", icon: "shield", group: "Администрирование" },
  {
    to: "/admin/deliveries",
    label: "Доставки писем",
    icon: "mail",
    group: "Администрирование",
  },
  { to: "/notifications", label: "Уведомления", icon: "bell", group: "Сервис" },
];

export function ClientLayout() {
  return <AppShell nav={CLIENT_NAV} />;
}

export function OfficerLayout() {
  // Администратор открывает реестр из своего меню: навигация должна остаться админской.
  const role = currentRole();
  return <AppShell nav={role === "ADMIN" ? ADMIN_NAV : OFFICER_NAV} />;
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
