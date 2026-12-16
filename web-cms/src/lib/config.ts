export function getApiBaseUrl(): string {
  const raw = import.meta.env.VITE_API_BASE_URL ?? '';
  return raw.trim().replace(/\/+$/, '');
}

export function getYandexMapsApiKey(): string {
  return (import.meta.env.VITE_YANDEX_MAPS_API_KEY ?? '').trim();
}

export function resolveApiUrl(path: string): string {
  if (/^https?:\/\//i.test(path)) {
    return path;
  }
  const base = getApiBaseUrl();
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  return `${base}${normalizedPath}`;
}

export function resolveMediaUrl(src: string | null | undefined): string | null {
  if (!src) return null;
  const trimmed = src.trim();
  if (!trimmed) return null;

  if (/^(https?:|blob:|data:)/i.test(trimmed)) {
    return trimmed;
  }

  const base = getApiBaseUrl();
  if (trimmed.startsWith('/uploads/') || trimmed.startsWith('/api/v1/uploads/')) {
    return `${base}${trimmed}`;
  }
  if (trimmed.startsWith('uploads/')) {
    return `${base}/${trimmed}`;
  }
  const cleanRelative = trimmed.replace(/^\/+/, '');
  return `${base}/uploads/${cleanRelative}`;
}
