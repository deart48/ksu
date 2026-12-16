import React, { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { Compass, Lock, User } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../lib/apiClient';

export const LoginPage: React.FC = () => {
  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = (location.state as { from?: string } | null)?.from || '/';

  const [loginValue, setLoginValue] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (isAuthenticated) {
    return <Navigate to={redirectTo} replace />;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (!loginValue.trim() || !password) {
      setError('Введите логин и пароль администратора');
      return;
    }

    setSubmitting(true);
    try {
      await login(loginValue, password);
      navigate(redirectTo, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError('Не удалось выполнить вход. Проверьте соединение с сервером.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="login-page">
      <div className="login-card">
        <div className="login-header">
          <div className="brand-icon brand-icon-lg">
            <Compass size={28} />
          </div>
          <h1>Мой Воронеж CMS</h1>
          <p>Вход в панель управления контентом и аналитикой</p>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="login-form">
          <label className="field">
            <span>Логин администратора</span>
            <div className="input-with-icon">
              <User size={16} />
              <input
                type="text"
                name="login"
                autoComplete="username"
                placeholder="demo_admin"
                value={loginValue}
                onChange={(e) => setLoginValue(e.target.value)}
                disabled={submitting}
              />
            </div>
          </label>

          <label className="field">
            <span>Пароль</span>
            <div className="input-with-icon">
              <Lock size={16} />
              <input
                type="password"
                name="password"
                autoComplete="current-password"
                placeholder="••••••••"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                disabled={submitting}
              />
            </div>
          </label>

          <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
            {submitting ? 'Вход...' : 'Войти в CMS'}
          </button>
        </form>

        <p className="login-note">
          Требуется учётная запись с ролью <code>ADMIN</code>.
        </p>
      </div>
    </div>
  );
};
