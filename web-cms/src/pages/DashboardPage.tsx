import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Eye,
  FolderKanban,
  MapPin,
  RefreshCw,
  Users,
} from 'lucide-react';
import { DailyViewsChart } from '../components/DailyViewsChart';
import { StatusBadge } from '../components/StatusBadge';
import { apiClient, ApiError } from '../lib/apiClient';
import { formatDateTime, formatMeters, formatPercent, formatRating } from '../lib/format';
import type {
  AdminAnalyticsOverviewDto,
  AdminAnomaliesResponse,
} from '../types/api';

const ANOMALY_PAGE_SIZE = 15;

export const DashboardPage: React.FC = () => {
  const [days, setDays] = useState<number>(30);
  const [overview, setOverview] = useState<AdminAnalyticsOverviewDto | null>(null);
  const [overviewLoading, setOverviewLoading] = useState<boolean>(true);
  const [overviewError, setOverviewError] = useState<string | null>(null);

  const [anomalyFilter, setAnomalyFilter] = useState<string>('');
  const [anomalyOffset, setAnomalyOffset] = useState<number>(0);
  const [anomalies, setAnomalies] = useState<AdminAnomaliesResponse | null>(null);
  const [anomaliesLoading, setAnomaliesLoading] = useState<boolean>(true);
  const [anomaliesError, setAnomaliesError] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    setOverviewLoading(true);
    setOverviewError(null);
    try {
      const data = await apiClient.getAnalyticsOverview({ days, topLimit: 10 });
      setOverview(data);
    } catch (err) {
      setOverviewError(
        err instanceof ApiError ? err.message : 'Не удалось загрузить аналитику'
      );
    } finally {
      setOverviewLoading(false);
    }
  }, [days]);

  const loadAnomalies = useCallback(async () => {
    setAnomaliesLoading(true);
    setAnomaliesError(null);
    try {
      const data = await apiClient.getAnomalies({
        anomalyType: anomalyFilter || undefined,
        limit: ANOMALY_PAGE_SIZE,
        offset: anomalyOffset,
      });
      setAnomalies(data);
    } catch (err) {
      setAnomaliesError(
        err instanceof ApiError ? err.message : 'Не удалось загрузить геоаномалии'
      );
    } finally {
      setAnomaliesLoading(false);
    }
  }, [anomalyFilter, anomalyOffset]);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  useEffect(() => {
    void loadAnomalies();
  }, [loadAnomalies]);

  const summary = overview?.summary;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Дашборд аналитики</h1>
          <p className="page-subtitle">
            Просмотры <code>poi_views</code>, чекины, популярные объекты и геоаномалии
          </p>
        </div>
        <div className="page-actions">
          <label className="inline-select">
            <span>Период:</span>
            <select
              aria-label="Период аналитики"
              value={days}
              onChange={(e) => setDays(Number(e.target.value))}
            >
              <option value={7}>7 дней</option>
              <option value={30}>30 дней</option>
              <option value={90}>90 дней</option>
            </select>
          </label>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => {
              void loadOverview();
              void loadAnomalies();
            }}
          >
            <RefreshCw size={15} />
            <span>Обновить</span>
          </button>
        </div>
      </div>

      {overviewError && (
        <div className="alert alert-error" role="alert">
          {overviewError}
        </div>
      )}

      {overviewLoading && !overview ? (
        <div className="card">Загрузка сводки аналитики...</div>
      ) : (
        summary && (
          <>
            <section className="kpi-grid" aria-label="Ключевые показатели">
              <div className="kpi-card">
                <div className="kpi-head">
                  <span>Точки (POI)</span>
                  <MapPin size={18} />
                </div>
                <div className="kpi-value">{summary.activePois}</div>
                <div className="kpi-meta">из {summary.totalPois} всего</div>
              </div>

              <div className="kpi-card">
                <div className="kpi-head">
                  <span>Подборки</span>
                  <FolderKanban size={18} />
                </div>
                <div className="kpi-value">{summary.activeCollections}</div>
                <div className="kpi-meta">из {summary.totalCollections} всего</div>
              </div>

              <div className="kpi-card">
                <div className="kpi-head">
                  <span>Пользователи</span>
                  <Users size={18} />
                </div>
                <div className="kpi-value">{summary.totalUsers}</div>
                <div className="kpi-meta">зарегистрировано</div>
              </div>

              <div className="kpi-card">
                <div className="kpi-head">
                  <span>Просмотры POI</span>
                  <Eye size={18} />
                </div>
                <div className="kpi-value">{summary.totalViews}</div>
                <div className="kpi-meta">
                  {summary.windowViews} за {overview?.days} дн.
                </div>
              </div>

              <div className="kpi-card">
                <div className="kpi-head">
                  <span>Чекины</span>
                  <CheckCircle2 size={18} />
                </div>
                <div className="kpi-value">{summary.totalCheckIns}</div>
                <div className="kpi-meta">
                  {summary.geoVerifiedCheckIns} гео-подтверждено
                </div>
              </div>

              <div className="kpi-card">
                <div className="kpi-head">
                  <span>Конверсия</span>
                  <Activity size={18} />
                </div>
                <div className="kpi-value">
                  {formatPercent(summary.overallConversionRate)}
                </div>
                <div className="kpi-meta">просмотр → чекин</div>
              </div>

              <div className="kpi-card kpi-card-warn">
                <div className="kpi-head">
                  <span>Геоаномалии</span>
                  <AlertTriangle size={18} />
                </div>
                <div className="kpi-value">{summary.totalGeoAnomalies}</div>
                <div className="kpi-meta">подозрительных отметок</div>
              </div>
            </section>

            <section className="card">
              <div className="card-header">
                <h2>Динамика просмотров и чекинов ({overview?.days} дн.)</h2>
              </div>
              <DailyViewsChart data={overview?.dailyViews ?? []} />
            </section>

            <div className="two-col-grid">
              <section className="card">
                <div className="card-header">
                  <h2>Популярные POI</h2>
                  <Link to="/pois" className="link-subtle">
                    Все точки →
                  </Link>
                </div>
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Объект</th>
                        <th>Статус</th>
                        <th>Просмотры</th>
                        <th>Уник.</th>
                        <th>Чекины</th>
                        <th>Конв.</th>
                        <th>Рейтинг</th>
                      </tr>
                    </thead>
                    <tbody>
                      {overview?.topPois.length ? (
                        overview.topPois.map((poi) => (
                          <tr key={poi.poiId}>
                            <td>
                              <Link to={`/pois/${poi.poiId}`} className="table-link">
                                {poi.title}
                              </Link>
                              <div className="cell-sub">{poi.poiId}</div>
                            </td>
                            <td>
                              <StatusBadge active={poi.isActive} />
                            </td>
                            <td>{poi.viewsCount}</td>
                            <td>{poi.uniqueViewersCount}</td>
                            <td>{poi.checkInsCount}</td>
                            <td>{formatPercent(poi.conversionRate)}</td>
                            <td>{formatRating(poi.averageRating, poi.ratingsCount)}</td>
                          </tr>
                        ))
                      ) : (
                        <tr>
                          <td colSpan={7} className="table-empty">
                            Нет данных о просмотрах POI
                          </td>
                        </tr>
                      )}
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="card">
                <div className="card-header">
                  <h2>Популярные подборки</h2>
                  <Link to="/collections" className="link-subtle">
                    Все подборки →
                  </Link>
                </div>
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Подборка</th>
                        <th>Точек</th>
                        <th>Просмотры</th>
                        <th>Чекины</th>
                        <th>Конв.</th>
                      </tr>
                    </thead>
                    <tbody>
                      {overview?.topCollections.length ? (
                        overview.topCollections.map((col) => (
                          <tr key={col.collectionId}>
                            <td>
                              <Link
                                to={`/collections/${col.collectionId}`}
                                className="table-link color-label"
                              >
                                <span
                                  className="color-dot"
                                  style={{ backgroundColor: col.color }}
                                />
                                {col.title}
                              </Link>
                              <div className="cell-sub">{col.collectionId}</div>
                            </td>
                            <td>{col.totalPois}</td>
                            <td>{col.viewsCount}</td>
                            <td>{col.checkInsCount}</td>
                            <td>{formatPercent(col.conversionRate)}</td>
                          </tr>
                        ))
                      ) : (
                        <tr>
                          <td colSpan={5} className="table-empty">
                            Нет данных по подборкам
                          </td>
                        </tr>
                      )}
                    </tbody>
                  </table>
                </div>
              </section>
            </div>
          </>
        )
      )}

      <section className="card">
        <div className="card-header">
          <div>
            <h2>Геоаномалии античита</h2>
            <p className="card-subtitle">
              Всего записей по фильтру: {anomalies?.total ?? 0}
            </p>
          </div>
          <div className="card-controls">
            <select
              aria-label="Фильтр типа геоаномалии"
              value={anomalyFilter}
              onChange={(e) => {
                setAnomalyFilter(e.target.value);
                setAnomalyOffset(0);
              }}
            >
              <option value="">Все типы</option>
              <option value="OUT_OF_RADIUS">OUT_OF_RADIUS</option>
              <option value="TELEPORT_SUSPECTED">TELEPORT_SUSPECTED</option>
            </select>
          </div>
        </div>

        {anomaliesError && (
          <div className="alert alert-error" role="alert">
            {anomaliesError}
          </div>
        )}

        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Пользователь</th>
                <th>Точка</th>
                <th>Тип</th>
                <th>До точки</th>
                <th>Перемещение / Скорость</th>
                <th>Детали</th>
                <th>Время</th>
              </tr>
            </thead>
            <tbody>
              {anomaliesLoading ? (
                <tr>
                  <td colSpan={7} className="table-empty">
                    Загрузка геоаномалий...
                  </td>
                </tr>
              ) : anomalies && anomalies.items.length > 0 ? (
                anomalies.items.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <div>{item.userName}</div>
                      <div className="cell-sub">@{item.userLogin}</div>
                    </td>
                    <td>
                      <Link to={`/pois/${item.pointId}`} className="table-link">
                        {item.pointTitle}
                      </Link>
                    </td>
                    <td>
                      <span
                        className={`badge ${
                          item.anomalyType === 'TELEPORT_SUSPECTED'
                            ? 'badge-danger'
                            : 'badge-warn'
                        }`}
                      >
                        {item.anomalyType}
                      </span>
                    </td>
                    <td>{formatMeters(item.distanceToPointMeters)}</td>
                    <td>
                      {item.distanceFromPreviousMeters !== null
                        ? `${formatMeters(item.distanceFromPreviousMeters)} / ${
                            item.speedMps !== null ? `${item.speedMps.toFixed(1)} м/с` : '—'
                          }`
                        : '—'}
                    </td>
                    <td className="cell-wrap">{item.details || '—'}</td>
                    <td>{formatDateTime(item.createdAt)}</td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={7} className="table-empty">
                    Геоаномалий не найдено
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {anomalies && anomalies.total > ANOMALY_PAGE_SIZE && (
          <div className="pagination-row">
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              disabled={anomalyOffset === 0}
              onClick={() =>
                setAnomalyOffset(Math.max(0, anomalyOffset - ANOMALY_PAGE_SIZE))
              }
            >
              Назад
            </button>
            <span className="pagination-info">
              {anomalyOffset + 1}–
              {Math.min(anomalyOffset + ANOMALY_PAGE_SIZE, anomalies.total)} из{' '}
              {anomalies.total}
            </span>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              disabled={anomalyOffset + ANOMALY_PAGE_SIZE >= anomalies.total}
              onClick={() => setAnomalyOffset(anomalyOffset + ANOMALY_PAGE_SIZE)}
            >
              Вперёд
            </button>
          </div>
        )}
      </section>
    </div>
  );
};
