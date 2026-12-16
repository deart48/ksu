import React from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Award,
  BarChart3,
  Compass,
  FolderKanban,
  LogOut,
  MapPin,
  Tags,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';

const NAV_ITEMS = [
  { to: '/', label: 'Дашборд', icon: BarChart3, end: true },
  { to: '/pois', label: 'Точки (POI)', icon: MapPin, end: false },
  { to: '/collections', label: 'Подборки', icon: FolderKanban, end: false },
  { to: '/tags', label: 'Теги', icon: Tags, end: false },
  { to: '/achievements', label: 'Достижения', icon: Award, end: false },
];

export const Layout: React.FC = () => {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="sidebar-brand">
          <div className="brand-icon">
            <Compass size={22} />
          </div>
          <div>
            <div className="brand-title">Мой Воронеж</div>
            <div className="brand-subtitle">Admin Web CMS</div>
          </div>
        </div>

        <nav className="sidebar-nav" aria-label="Основная навигация">
          {NAV_ITEMS.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                `nav-link ${isActive ? 'nav-link-active' : ''}`
              }
            >
              <Icon size={18} />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="user-pill">
            <div className="user-name">{user?.name || user?.login || 'Admin'}</div>
            <div className="user-role">
              {user?.login} · {user?.role}
            </div>
          </div>
          <button
            type="button"
            className="btn btn-secondary btn-full"
            onClick={handleLogout}
          >
            <LogOut size={16} />
            <span>Выйти</span>
          </button>
        </div>
      </aside>

      <main className="main-content">
        <Outlet />
      </main>
    </div>
  );
};
