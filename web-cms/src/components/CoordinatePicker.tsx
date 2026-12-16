import React, { useEffect, useRef, useState } from 'react';
import { MapPin, Navigation } from 'lucide-react';
import { getYandexMapsApiKey } from '../lib/config';

interface CoordinatePickerProps {
  latitude: number;
  longitude: number;
  onChange: (lat: number, lng: number) => void;
}

interface YMapsPlacemark {
  geometry: {
    setCoordinates: (coords: [number, number]) => void;
    getCoordinates: () => [number, number];
  };
  events: {
    add: (event: string, cb: () => void) => void;
  };
}

interface YMapsMap {
  setCenter: (coords: [number, number]) => void;
  geoObjects: {
    add: (obj: YMapsPlacemark) => void;
  };
  events: {
    add: (event: string, cb: (e: { get: (key: string) => [number, number] }) => void) => void;
  };
  destroy: () => void;
}

interface YMapsGlobal {
  ready: (cb: () => void) => void;
  Map: new (
    container: HTMLElement,
    state: { center: [number, number]; zoom: number; controls?: string[] }
  ) => YMapsMap;
  Placemark: new (
    coords: [number, number],
    properties?: Record<string, string>,
    options?: Record<string, unknown>
  ) => YMapsPlacemark;
}

declare global {
  interface Window {
    ymaps?: YMapsGlobal;
  }
}

const VORONEZH_BOUNDS = {
  minLat: 51.58,
  maxLat: 51.76,
  minLng: 39.06,
  maxLng: 39.36,
};

const VORONEZH_PRESETS = [
  { label: 'Адмиралтейская пл.', lat: 51.6686, lng: 39.2115 },
  { label: 'Кольцовский сквер', lat: 51.6615, lng: 39.2005 },
  { label: 'Площадь Ленина', lat: 51.6606, lng: 39.2003 },
  { label: 'Благовещенский собор', lat: 51.6742, lng: 39.2099 },
];

const FALLBACK_LANDMARKS = [
  { name: 'Центр / пл. Ленина', lat: 51.6606, lng: 39.2003 },
  { name: 'Адмиралтейская пл.', lat: 51.6686, lng: 39.2115 },
  { name: 'Парк «Алые паруса»', lat: 51.6533, lng: 39.2367 },
  { name: 'Чернавский мост', lat: 51.6645, lng: 39.2248 },
];

function clamp(value: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, value));
}

function roundCoord(value: number): number {
  return Number(value.toFixed(6));
}

let ymapsLoaderPromise: Promise<YMapsGlobal> | null = null;

function loadYandexMapsScript(apiKey: string): Promise<YMapsGlobal> {
  if (window.ymaps) {
    return new Promise((resolve) => {
      window.ymaps!.ready(() => resolve(window.ymaps!));
    });
  }
  if (ymapsLoaderPromise) {
    return ymapsLoaderPromise;
  }

  ymapsLoaderPromise = new Promise((resolve, reject) => {
    const script = document.createElement('script');
    script.src = `https://api-maps.yandex.ru/2.1/?apikey=${encodeURIComponent(apiKey)}&lang=ru_RU`;
    script.async = true;
    script.onload = () => {
      if (!window.ymaps) {
        reject(new Error('Yandex Maps global not initialized'));
        return;
      }
      window.ymaps.ready(() => resolve(window.ymaps!));
    };
    script.onerror = () => {
      ymapsLoaderPromise = null;
      reject(new Error('Failed to load Yandex Maps JS API'));
    };
    document.head.appendChild(script);
  });

  return ymapsLoaderPromise;
}

export const CoordinatePicker: React.FC<CoordinatePickerProps> = ({
  latitude,
  longitude,
  onChange,
}) => {
  const yandexApiKey = getYandexMapsApiKey();
  const [mode, setMode] = useState<'yandex' | 'fallback'>(
    yandexApiKey ? 'yandex' : 'fallback'
  );
  const [yandexStatus, setYandexStatus] = useState<'idle' | 'loading' | 'ready' | 'error'>(
    yandexApiKey ? 'loading' : 'idle'
  );

  const mapContainerRef = useRef<HTMLDivElement | null>(null);
  const mapInstanceRef = useRef<YMapsMap | null>(null);
  const placemarkRef = useRef<YMapsPlacemark | null>(null);
  const onChangeRef = useRef(onChange);
  onChangeRef.current = onChange;

  useEffect(() => {
    if (!yandexApiKey || mode !== 'yandex') {
      return;
    }

    let cancelled = false;
    setYandexStatus('loading');

    loadYandexMapsScript(yandexApiKey)
      .then((ymaps) => {
        if (cancelled || !mapContainerRef.current) return;

        const map = new ymaps.Map(mapContainerRef.current, {
          center: [latitude, longitude],
          zoom: 14,
          controls: ['zoomControl', 'searchControl', 'geolocationControl'],
        });

        const placemark = new ymaps.Placemark(
          [latitude, longitude],
          { hintContent: 'Позиция POI' },
          { draggable: true, preset: 'islands#redDotIcon' }
        );

        placemark.events.add('dragend', () => {
          const [nextLat, nextLng] = placemark.geometry.getCoordinates();
          onChangeRef.current(roundCoord(nextLat), roundCoord(nextLng));
        });

        map.events.add('click', (event) => {
          const [nextLat, nextLng] = event.get('coords');
          placemark.geometry.setCoordinates([nextLat, nextLng]);
          onChangeRef.current(roundCoord(nextLat), roundCoord(nextLng));
        });

        map.geoObjects.add(placemark);
        mapInstanceRef.current = map;
        placemarkRef.current = placemark;
        setYandexStatus('ready');
      })
      .catch(() => {
        if (cancelled) return;
        setYandexStatus('error');
        setMode('fallback');
      });

    return () => {
      cancelled = true;
      if (mapInstanceRef.current) {
        mapInstanceRef.current.destroy();
        mapInstanceRef.current = null;
        placemarkRef.current = null;
      }
    };
    // Initialize Yandex Map once when entering yandex mode
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [yandexApiKey, mode]);

  useEffect(() => {
    if (mode === 'yandex' && placemarkRef.current && mapInstanceRef.current) {
      placemarkRef.current.geometry.setCoordinates([latitude, longitude]);
      mapInstanceRef.current.setCenter([latitude, longitude]);
    }
  }, [latitude, longitude, mode]);

  const toSvgX = (lng: number) => {
    const ratio =
      (lng - VORONEZH_BOUNDS.minLng) /
      (VORONEZH_BOUNDS.maxLng - VORONEZH_BOUNDS.minLng);
    return clamp(ratio, 0.02, 0.98) * 600;
  };

  const toSvgY = (lat: number) => {
    const ratio =
      (VORONEZH_BOUNDS.maxLat - lat) /
      (VORONEZH_BOUNDS.maxLat - VORONEZH_BOUNDS.minLat);
    return clamp(ratio, 0.02, 0.98) * 320;
  };

  const handleFallbackClick = (event: React.MouseEvent<SVGSVGElement>) => {
    const rect = event.currentTarget.getBoundingClientRect();
    if (!rect.width || !rect.height) return;
    const relX = clamp((event.clientX - rect.left) / rect.width, 0, 1);
    const relY = clamp((event.clientY - rect.top) / rect.height, 0, 1);

    const nextLng =
      VORONEZH_BOUNDS.minLng +
      relX * (VORONEZH_BOUNDS.maxLng - VORONEZH_BOUNDS.minLng);
    const nextLat =
      VORONEZH_BOUNDS.maxLat -
      relY * (VORONEZH_BOUNDS.maxLat - VORONEZH_BOUNDS.minLat);

    onChange(roundCoord(nextLat), roundCoord(nextLng));
  };

  const markerX = toSvgX(longitude);
  const markerY = toSvgY(latitude);

  return (
    <div className="coord-picker">
      <div className="coord-inputs-row">
        <label className="field">
          <span>Широта (latitude)</span>
          <input
            type="number"
            step="0.000001"
            min={-90}
            max={90}
            value={Number.isFinite(latitude) ? latitude : 0}
            onChange={(e) => {
              const val = Number(e.target.value);
              if (!Number.isNaN(val)) {
                onChange(clamp(val, -90, 90), longitude);
              }
            }}
          />
        </label>
        <label className="field">
          <span>Долгота (longitude)</span>
          <input
            type="number"
            step="0.000001"
            min={-180}
            max={180}
            value={Number.isFinite(longitude) ? longitude : 0}
            onChange={(e) => {
              const val = Number(e.target.value);
              if (!Number.isNaN(val)) {
                onChange(latitude, clamp(val, -180, 180));
              }
            }}
          />
        </label>
      </div>

      <div className="coord-presets">
        <span className="coord-presets-label">
          <Navigation size={14} /> Быстрый центр:
        </span>
        {VORONEZH_PRESETS.map((preset) => (
          <button
            key={preset.label}
            type="button"
            className="btn btn-ghost btn-xs"
            onClick={() => onChange(preset.lat, preset.lng)}
          >
            {preset.label}
          </button>
        ))}
      </div>

      {mode === 'yandex' ? (
        <div className="yandex-map-wrapper">
          {yandexStatus === 'loading' && (
            <div className="map-status-banner">Загрузка Яндекс.Карт...</div>
          )}
          <div
            ref={mapContainerRef}
            className="yandex-map-container"
            data-testid="yandex-map-container"
          />
          <p className="field-hint">
            Кликните по карте или перетащите маркер, чтобы выбрать координаты точки.
          </p>
        </div>
      ) : (
        <div className="fallback-map-wrapper">
          <div className="fallback-map-header">
            <span className="badge badge-neutral">
              <MapPin size={13} /> Интерактивная схема Воронежа (без API-ключа Яндекс.Карт)
            </span>
            <span className="mono-text">
              {latitude.toFixed(5)}, {longitude.toFixed(5)}
            </span>
          </div>
          <svg
            viewBox="0 0 600 320"
            className="fallback-map-svg"
            role="img"
            aria-label="Интерактивная карта выбора координат Воронежа"
            data-testid="fallback-coord-map"
            onClick={handleFallbackClick}
          >
            <defs>
              <pattern id="voronezh-grid" width="40" height="40" patternUnits="userSpaceOnUse">
                <path
                  d="M 40 0 L 0 0 0 40"
                  fill="none"
                  stroke="#e2e8f0"
                  strokeWidth="1"
                />
              </pattern>
            </defs>
            <rect width="600" height="320" fill="#f8fafc" />
            <rect width="600" height="320" fill="url(#voronezh-grid)" />
            {/* Stylized Voronezh Reservoir */}
            <path
              d="M 355 0 C 370 70, 395 140, 385 215 C 375 265, 360 295, 345 320 L 420 320 C 435 280, 445 210, 438 140 C 430 70, 415 30, 405 0 Z"
              fill="#dbeafe"
              stroke="#93c5fd"
              strokeWidth="1.5"
            />
            {FALLBACK_LANDMARKS.map((lm) => {
              const lx = toSvgX(lm.lng);
              const ly = toSvgY(lm.lat);
              return (
                <g key={lm.name} className="fallback-landmark">
                  <circle cx={lx} cy={ly} r="4" fill="#64748b" />
                  <text x={lx + 7} y={ly + 4} fontSize="10" fill="#475569">
                    {lm.name}
                  </text>
                </g>
              );
            })}
            {/* Active POI Pin */}
            <g data-testid="fallback-map-pin" transform={`translate(${markerX}, ${markerY})`}>
              <circle r="14" fill="rgba(239, 68, 68, 0.18)" />
              <circle r="6" fill="#dc2626" stroke="#ffffff" strokeWidth="2" />
            </g>
          </svg>
          <p className="field-hint">
            Кликните по схеме, чтобы переместить маркер, или введите точные координаты выше. Для
            полной карты задайте <code>VITE_YANDEX_MAPS_API_KEY</code>.
          </p>
        </div>
      )}
    </div>
  );
};
