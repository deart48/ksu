import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import { AuthProvider } from '../context/AuthContext';
import { apiClient } from '../lib/apiClient';

describe('Auth routing and LoginPage', () => {
  beforeEach(async () => {
    window.localStorage.clear();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(new Response(JSON.stringify({ success: true }), { status: 200 }))
    );
    await apiClient.logout();
    vi.unstubAllGlobals();
  });

  it('redirects unauthenticated users to /login', () => {
    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/pois']}>
          <AppRoutes />
        </MemoryRouter>
      </AuthProvider>
    );

    expect(screen.getByRole('heading', { name: /Мой Воронеж CMS/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Войти в CMS/i })).toBeInTheDocument();
  });

  it('shows error message when non-admin logs in', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            success: true,
            accessToken: 'tok',
            refreshToken: 'ref',
            expiresIn: 900,
            userId: 'u1',
            user: {
              id: 'u1',
              login: 'demo_user1',
              name: 'User',
              role: 'USER',
              streakDays: 1,
              longestStreakDays: 1,
            },
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        )
      )
    );

    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/login']}>
          <AppRoutes />
        </MemoryRouter>
      </AuthProvider>
    );

    await user.type(screen.getByPlaceholderText('demo_admin'), 'demo_user1');
    await user.type(screen.getByPlaceholderText('••••••••'), 'demo1234');
    await user.click(screen.getByRole('button', { name: /Войти в CMS/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/ADMIN/);
    });
  });
});
