import { clearAuthSession, loadAuthSession, saveAuthSession } from './authStorage';
import { resolveApiUrl, resolveMediaUrl } from './config';
import type {
  AddCollectionPoiRequest,
  AdminAchievementDto,
  AdminAnalyticsOverviewDto,
  AdminAnomaliesResponse,
  AdminCollectionDetailDto,
  AdminCollectionDto,
  AdminCreateCollectionRequest,
  AdminMediaUploadResponse,
  AdminPoiDto,
  AdminPoiListResponse,
  AdminTagUpsertRequest,
  AdminUpdateCollectionRequest,
  AdminUpsertPoiRequest,
  ApiResponse,
  AuthResponse,
  AuthSession,
  DeleteResultDto,
  MediaCategory,
  TagDto,
  UpdateCollectionPoisRequest,
} from '../types/api';

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;

  constructor(message: string, status: number, code?: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

type SessionListener = (session: AuthSession | null) => void;

class AdminApiClient {
  private session: AuthSession | null = loadAuthSession();
  private refreshPromise: Promise<AuthSession> | null = null;
  private listeners = new Set<SessionListener>();

  subscribe(listener: SessionListener): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  private notify(): void {
    for (const listener of this.listeners) {
      listener(this.session);
    }
  }

  getSession(): AuthSession | null {
    return this.session;
  }

  syncSessionFromStorage(): AuthSession | null {
    this.session = loadAuthSession();
    return this.session;
  }

  private setSession(session: AuthSession | null): void {
    this.session = session;
    if (session) {
      saveAuthSession(session);
    } else {
      clearAuthSession();
    }
    this.notify();
  }

  async login(login: string, password: string): Promise<AuthSession> {
    const response = await fetch(resolveApiUrl('/api/v1/auth/login'), {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({ login: login.trim(), password }),
    });

    const payload = (await this.safeJson<AuthResponse>(response)) ?? null;
    if (!response.ok || !payload || !payload.success) {
      const msg = payload?.message || `Ошибка входа (${response.status})`;
      throw new ApiError(msg, response.status, 'LOGIN_FAILED');
    }

    const accessToken = payload.accessToken || payload.token;
    const refreshToken = payload.refreshToken;
    const user = payload.user;

    if (!accessToken || !refreshToken || !user) {
      throw new ApiError('Сервер не вернул токены авторизации', 500, 'INVALID_AUTH_PAYLOAD');
    }

    if (user.role !== 'ADMIN') {
      // Best-effort revoke the non-admin session so no dangling refresh token remains
      void fetch(resolveApiUrl('/api/v1/auth/logout'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${accessToken}`,
        },
        body: JSON.stringify({ refreshToken, allDevices: false }),
      }).catch(() => undefined);

      throw new ApiError(
        'Доступ к CMS разрешён только пользователям с ролью ADMIN',
        403,
        'FORBIDDEN_ROLE'
      );
    }

    const expiresAt =
      typeof payload.expiresIn === 'number'
        ? Date.now() + payload.expiresIn * 1000
        : null;

    const nextSession: AuthSession = {
      accessToken,
      refreshToken,
      expiresAt,
      user,
    };

    this.setSession(nextSession);
    return nextSession;
  }

  async logout(): Promise<void> {
    const current = this.session;
    this.setSession(null);
    if (!current) return;

    try {
      await fetch(resolveApiUrl('/api/v1/auth/logout'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${current.accessToken}`,
        },
        body: JSON.stringify({
          refreshToken: current.refreshToken,
          allDevices: false,
        }),
      });
    } catch {
      // Ignore network errors on logout; local session is already cleared.
    }
  }

  async refreshTokens(): Promise<AuthSession> {
    if (this.refreshPromise) {
      return this.refreshPromise;
    }

    const current = this.session;
    if (!current?.refreshToken) {
      this.setSession(null);
      throw new ApiError('Сессия истекла, войдите снова', 401, 'NO_REFRESH_TOKEN');
    }

    this.refreshPromise = (async () => {
      try {
        const response = await fetch(resolveApiUrl('/api/v1/auth/refresh'), {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Accept: 'application/json',
          },
          body: JSON.stringify({ refreshToken: current.refreshToken }),
        });

        const payload = await this.safeJson<AuthResponse>(response);
        if (!response.ok || !payload || !payload.success) {
          this.setSession(null);
          throw new ApiError(
            payload?.message || 'Сессия истекла, выполните вход повторно',
            response.status || 401,
            'REFRESH_FAILED'
          );
        }

        const accessToken = payload.accessToken || payload.token;
        const refreshToken = payload.refreshToken;
        const user = payload.user ?? current.user;

        if (!accessToken || !refreshToken) {
          this.setSession(null);
          throw new ApiError('Некорректный ответ обновления токена', 401, 'REFRESH_INVALID');
        }

        if (user.role !== 'ADMIN') {
          this.setSession(null);
          throw new ApiError('Недостаточно прав (требуется ADMIN)', 403, 'FORBIDDEN_ROLE');
        }

        const nextSession: AuthSession = {
          accessToken,
          refreshToken,
          expiresAt:
            typeof payload.expiresIn === 'number'
              ? Date.now() + payload.expiresIn * 1000
              : null,
          user,
        };
        this.setSession(nextSession);
        return nextSession;
      } catch (err) {
        if (err instanceof ApiError) {
          throw err;
        }
        throw new ApiError('Ошибка сети при обновлении токена', 0, 'NETWORK_ERROR');
      } finally {
        this.refreshPromise = null;
      }
    })();

    return this.refreshPromise;
  }

  async request<T>(
    path: string,
    init: RequestInit = {},
    retried = false
  ): Promise<T> {
    const activeSession = this.session;
    if (!activeSession) {
      throw new ApiError('Требуется авторизация', 401, 'UNAUTHENTICATED');
    }

    const headers = new Headers(init.headers);
    headers.set('Authorization', `Bearer ${activeSession.accessToken}`);
    if (!headers.has('Accept')) {
      headers.set('Accept', 'application/json');
    }
    if (init.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }

    const response = await fetch(resolveApiUrl(path), {
      ...init,
      headers,
    });

    if (response.status === 401 && !retried) {
      await this.refreshTokens();
      return this.request<T>(path, init, true);
    }

    const payload = await this.safeJson<ApiResponse<T>>(response);
    if (!response.ok || !payload || !payload.success) {
      if (response.status === 401) {
        this.setSession(null);
      }
      const message =
        payload?.message || `Ошибка запроса (${response.status})`;
      throw new ApiError(message, response.status);
    }

    return payload.data as T;
  }

  async fetchProtectedBlob(src: string, retried = false): Promise<Blob> {
    const url = resolveMediaUrl(src);
    if (!url) {
      throw new ApiError('Пустой путь к изображению', 400);
    }
    const activeSession = this.session;
    if (!activeSession) {
      throw new ApiError('Требуется авторизация', 401);
    }

    const response = await fetch(url, {
      method: 'GET',
      headers: {
        Authorization: `Bearer ${activeSession.accessToken}`,
      },
    });

    if (response.status === 401 && !retried) {
      await this.refreshTokens();
      return this.fetchProtectedBlob(src, true);
    }

    if (!response.ok) {
      throw new ApiError(`Не удалось загрузить изображение (${response.status})`, response.status);
    }

    return response.blob();
  }

  private async safeJson<T>(response: Response): Promise<T | null> {
    try {
      return (await response.json()) as T;
    } catch {
      return null;
    }
  }

  // ---- Analytics & Anomalies ----

  getAnalyticsOverview(params?: { days?: number; topLimit?: number }): Promise<AdminAnalyticsOverviewDto> {
    const query = new URLSearchParams();
    if (params?.days) query.set('days', String(params.days));
    if (params?.topLimit) query.set('topLimit', String(params.topLimit));
    const qs = query.toString();
    return this.request<AdminAnalyticsOverviewDto>(
      `/api/v1/admin/analytics/overview${qs ? `?${qs}` : ''}`
    );
  }

  getAnomalies(params?: {
    anomalyType?: string;
    limit?: number;
    offset?: number;
  }): Promise<AdminAnomaliesResponse> {
    const query = new URLSearchParams();
    if (params?.anomalyType) query.set('anomalyType', params.anomalyType);
    if (params?.limit !== undefined) query.set('limit', String(params.limit));
    if (params?.offset !== undefined) query.set('offset', String(params.offset));
    const qs = query.toString();
    return this.request<AdminAnomaliesResponse>(
      `/api/v1/admin/anomalies${qs ? `?${qs}` : ''}`
    );
  }

  // ---- POIs ----

  listPois(params?: {
    search?: string;
    collectionId?: string;
    tagId?: string;
    includeInactive?: boolean;
    limit?: number;
    offset?: number;
  }): Promise<AdminPoiListResponse> {
    const query = new URLSearchParams();
    if (params?.search?.trim()) query.set('search', params.search.trim());
    if (params?.collectionId) query.set('collectionId', params.collectionId);
    if (params?.tagId) query.set('tagId', params.tagId);
    if (params?.includeInactive !== undefined) {
      query.set('includeInactive', String(params.includeInactive));
    }
    if (params?.limit !== undefined) query.set('limit', String(params.limit));
    if (params?.offset !== undefined) query.set('offset', String(params.offset));
    const qs = query.toString();
    return this.request<AdminPoiListResponse>(
      `/api/v1/admin/poi${qs ? `?${qs}` : ''}`
    );
  }

  getPoi(id: string): Promise<AdminPoiDto> {
    return this.request<AdminPoiDto>(`/api/v1/admin/poi/${encodeURIComponent(id)}`);
  }

  createPoi(body: AdminUpsertPoiRequest): Promise<AdminPoiDto> {
    return this.request<AdminPoiDto>('/api/v1/admin/poi', {
      method: 'POST',
      body: JSON.stringify(body),
    });
  }

  updatePoi(id: string, body: AdminUpsertPoiRequest): Promise<AdminPoiDto> {
    return this.request<AdminPoiDto>(`/api/v1/admin/poi/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(body),
    });
  }

  deletePoi(id: string, soft = false): Promise<DeleteResultDto> {
    return this.request<DeleteResultDto>(
      `/api/v1/admin/poi/${encodeURIComponent(id)}?soft=${soft}`,
      { method: 'DELETE' }
    );
  }

  uploadPoiImage(id: string, file: File): Promise<AdminMediaUploadResponse> {
    const form = new FormData();
    form.append('image', file);
    return this.request<AdminMediaUploadResponse>(
      `/api/v1/admin/poi/${encodeURIComponent(id)}/image`,
      {
        method: 'POST',
        body: form,
      }
    );
  }

  // ---- Collections ----

  listCollections(includeInactive = true): Promise<AdminCollectionDto[]> {
    return this.request<AdminCollectionDto[]>(
      `/api/v1/admin/collections?includeInactive=${includeInactive}`
    );
  }

  getCollection(id: string): Promise<AdminCollectionDetailDto> {
    return this.request<AdminCollectionDetailDto>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}`
    );
  }

  createCollection(body: AdminCreateCollectionRequest): Promise<AdminCollectionDetailDto> {
    return this.request<AdminCollectionDetailDto>('/api/v1/admin/collections', {
      method: 'POST',
      body: JSON.stringify(body),
    });
  }

  updateCollection(
    id: string,
    body: AdminUpdateCollectionRequest
  ): Promise<AdminCollectionDetailDto> {
    return this.request<AdminCollectionDetailDto>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}`,
      {
        method: 'PUT',
        body: JSON.stringify(body),
      }
    );
  }

  deleteCollection(id: string, soft = false): Promise<DeleteResultDto> {
    return this.request<DeleteResultDto>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}?soft=${soft}`,
      { method: 'DELETE' }
    );
  }

  replaceCollectionPois(
    id: string,
    body: UpdateCollectionPoisRequest
  ): Promise<AdminCollectionDetailDto> {
    return this.request<AdminCollectionDetailDto>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}/pois`,
      {
        method: 'PUT',
        body: JSON.stringify(body),
      }
    );
  }

  upsertCollectionPoi(
    id: string,
    body: AddCollectionPoiRequest
  ): Promise<AdminCollectionDetailDto> {
    return this.request<AdminCollectionDetailDto>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}/pois`,
      {
        method: 'POST',
        body: JSON.stringify(body),
      }
    );
  }

  removeCollectionPoi(id: string, poiId: string): Promise<AdminCollectionDetailDto> {
    return this.request<AdminCollectionDetailDto>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}/pois/${encodeURIComponent(poiId)}`,
      { method: 'DELETE' }
    );
  }

  uploadCollectionImage(
    id: string,
    file: File,
    kind: 'image' | 'icon' = 'image'
  ): Promise<AdminMediaUploadResponse> {
    const form = new FormData();
    form.append('image', file);
    return this.request<AdminMediaUploadResponse>(
      `/api/v1/admin/collections/${encodeURIComponent(id)}/image?kind=${kind}`,
      {
        method: 'POST',
        body: form,
      }
    );
  }

  // ---- Tags ----

  listTags(): Promise<TagDto[]> {
    return this.request<TagDto[]>('/api/v1/admin/tags');
  }

  createTag(body: AdminTagUpsertRequest): Promise<TagDto> {
    return this.request<TagDto>('/api/v1/admin/tags', {
      method: 'POST',
      body: JSON.stringify(body),
    });
  }

  updateTag(id: string, body: AdminTagUpsertRequest): Promise<TagDto> {
    return this.request<TagDto>(`/api/v1/admin/tags/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(body),
    });
  }

  deleteTag(id: string): Promise<DeleteResultDto> {
    return this.request<DeleteResultDto>(
      `/api/v1/admin/tags/${encodeURIComponent(id)}`,
      { method: 'DELETE' }
    );
  }

  // ---- Achievements & Generic Media ----

  listAchievements(): Promise<AdminAchievementDto[]> {
    return this.request<AdminAchievementDto[]>('/api/v1/admin/achievements');
  }

  uploadAchievementImage(id: string, file: File): Promise<AdminMediaUploadResponse> {
    const form = new FormData();
    form.append('image', file);
    return this.request<AdminMediaUploadResponse>(
      `/api/v1/admin/achievements/${encodeURIComponent(id)}/image`,
      {
        method: 'POST',
        body: form,
      }
    );
  }

  uploadGenericMedia(
    file: File,
    category: MediaCategory = 'points'
  ): Promise<AdminMediaUploadResponse> {
    const form = new FormData();
    form.append('image', file);
    return this.request<AdminMediaUploadResponse>(
      `/api/v1/admin/media/upload?category=${encodeURIComponent(category)}`,
      {
        method: 'POST',
        body: form,
      }
    );
  }
}

export const apiClient = new AdminApiClient();
