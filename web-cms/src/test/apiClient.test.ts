import { beforeEach, describe, expect, it, vi } from 'vitest';
import { apiClient, ApiError } from '../lib/apiClient';
import { AUTH_STORAGE_KEY } from '../lib/authStorage';

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

const ADMIN_USER = {
  id: 'admin-1',
  login: 'demo_admin',
  name: 'Администратор',
  role: 'ADMIN',
  streakDays: 1,
  longestStreakDays: 1,
};

describe('AdminApiClient', () => {
  beforeEach(async () => {
    window.localStorage.clear();
    // Ensure client in-memory session is reset
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse({ success: true })));
    await apiClient.logout();
    vi.unstubAllGlobals();
  });

  it('persists session on ADMIN login', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      jsonResponse({
        success: true,
        accessToken: 'access-1',
        refreshToken: 'refresh-1',
        expiresIn: 900,
        userId: ADMIN_USER.id,
        user: ADMIN_USER,
      })
    );
    vi.stubGlobal('fetch', fetchMock);

    const session = await apiClient.login('demo_admin', 'demo1234');
    expect(session.accessToken).toBe('access-1');
    expect(session.user.role).toBe('ADMIN');
    expect(window.localStorage.getItem(AUTH_STORAGE_KEY)).toContain('access-1');
  });

  it('rejects non-ADMIN user on login and does not persist session', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        jsonResponse({
          success: true,
          accessToken: 'user-access',
          refreshToken: 'user-refresh',
          expiresIn: 900,
          userId: 'user-1',
          user: { ...ADMIN_USER, id: 'user-1', login: 'demo_user1', role: 'USER' },
        })
      )
      .mockResolvedValueOnce(jsonResponse({ success: true }));

    vi.stubGlobal('fetch', fetchMock);

    await expect(apiClient.login('demo_user1', 'demo1234')).rejects.toMatchObject({
      status: 403,
      code: 'FORBIDDEN_ROLE',
    });

    expect(apiClient.getSession()).toBeNull();
    expect(window.localStorage.getItem(AUTH_STORAGE_KEY)).toBeNull();
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[1][0]).toContain('/api/v1/auth/logout');
  });

  it('refreshes token once on 401 and retries concurrent requests', async () => {
    const loginFetch = vi.fn().mockResolvedValue(
      jsonResponse({
        success: true,
        accessToken: 'expired-access',
        refreshToken: 'refresh-1',
        expiresIn: 900,
        userId: ADMIN_USER.id,
        user: ADMIN_USER,
      })
    );
    vi.stubGlobal('fetch', loginFetch);
    await apiClient.login('demo_admin', 'demo1234');

    let refreshCount = 0;
    const apiFetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const authHeader =
        init?.headers instanceof Headers
          ? init.headers.get('Authorization')
          : (init?.headers as Record<string, string> | undefined)?.Authorization;

      if (url.endsWith('/api/v1/auth/refresh')) {
        refreshCount += 1;
        return jsonResponse({
          success: true,
          accessToken: 'fresh-access',
          refreshToken: 'refresh-2',
          expiresIn: 900,
          userId: ADMIN_USER.id,
          user: ADMIN_USER,
        });
      }

      if (authHeader === 'Bearer expired-access') {
        return jsonResponse(
          { success: false, data: null, message: 'Expired' },
          401
        );
      }

      if (url.includes('/api/v1/admin/tags')) {
        return jsonResponse({ success: true, data: [{ id: 'arch', name: 'Архитектура', slug: 'arch', category: 'theme', poiCount: 5 }], message: null });
      }
      return jsonResponse({ success: true, data: [], message: null });
    });

    vi.stubGlobal('fetch', apiFetch);

    const [tags, collections] = await Promise.all([
      apiClient.listTags(),
      apiClient.listCollections(),
    ]);

    expect(refreshCount).toBe(1);
    expect(tags).toHaveLength(1);
    expect(collections).toEqual([]);
    expect(apiClient.getSession()?.accessToken).toBe('fresh-access');
    expect(apiClient.getSession()?.refreshToken).toBe('refresh-2');
  });

  it('clears session when refresh fails with 401', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse({
          success: true,
          accessToken: 'expired-access',
          refreshToken: 'bad-refresh',
          expiresIn: 900,
          userId: ADMIN_USER.id,
          user: ADMIN_USER,
        })
      )
    );
    await apiClient.login('demo_admin', 'demo1234');

    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse({ success: false, data: null, message: 'Invalid refresh token' }, 401)
      )
    );

    await expect(apiClient.listTags()).rejects.toBeInstanceOf(ApiError);
    expect(apiClient.getSession()).toBeNull();
    expect(window.localStorage.getItem(AUTH_STORAGE_KEY)).toBeNull();
  });
});
