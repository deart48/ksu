import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { EyeOff, Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { AuthImage } from '../components/AuthImage';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { StatusBadge } from '../components/StatusBadge';
import { apiClient, ApiError } from '../lib/apiClient';
import { formatRating } from '../lib/format';
import type { AdminCollectionDto, AdminPoiDto, TagDto } from '../types/api';

const PAGE_SIZE = 25;

export const PoisPage: React.FC = () => {
  const [searchInput, setSearchInput] = useState('');
  const [appliedSearch, setAppliedSearch] = useState('');
  const [tagId, setTagId] = useState('');
  const [collectionId, setCollectionId] = useState('');
  const [includeInactive, setIncludeInactive] = useState(true);
  const [offset, setOffset] = useState(0);

  const [pois, setPois] = useState<AdminPoiDto[]>([]);
  const [total, setTotal] = useState(0);
  const [tags, setTags] = useState<TagDto[]>([]);
  const [collections, setCollections] = useState<AdminCollectionDto[]>([]);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<{
    poi: AdminPoiDto;
    soft: boolean;
  } | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    Promise.all([apiClient.listTags(), apiClient.listCollections(true)])
      .then(([loadedTags, loadedCols]) => {
        setTags(loadedTags);
        setCollections(loadedCols);
      })
      .catch(() => {
        // Non-blocking filter metadata load
      });
  }, []);

  const loadPois = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiClient.listPois({
        search: appliedSearch || undefined,
        tagId: tagId || undefined,
        collectionId: collectionId || undefined,
        includeInactive,
        limit: PAGE_SIZE,
        offset,
      });
      setPois(res.items);
      setTotal(res.total);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка загрузки точек');
    } finally {
      setLoading(false);
    }
  }, [appliedSearch, tagId, collectionId, includeInactive, offset]);

  useEffect(() => {
    void loadPois();
  }, [loadPois]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setOffset(0);
    setAppliedSearch(searchInput.trim());
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    try {
      await apiClient.deletePoi(deleteTarget.poi.id, deleteTarget.soft);
      setDeleteTarget(null);
      await loadPois();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка удаления POI');
    } finally {
      setDeleting(false);
    }
  };

  const tagNameMap = new Map(tags.map((t) => [t.id, t.name]));

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Каталог точек (POI)</h1>
          <p className="page-subtitle">Найдено объектов: {total}</p>
        </div>
        <Link to="/pois/new" className="btn btn-primary">
          <Plus size={16} />
          <span>Создать POI</span>
        </Link>
      </div>

      <section className="card">
        <form onSubmit={handleSearchSubmit} className="filters-bar">
          <div className="search-box">
            <Search size={16} />
            <input
              type="search"
              placeholder="Поиск по ID, названию, адресу..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />
          </div>

          <select
            aria-label="Фильтр по тегу"
            value={tagId}
            onChange={(e) => {
              setTagId(e.target.value);
              setOffset(0);
            }}
          >
            <option value="">Все теги</option>
            {tags.map((tag) => (
              <option key={tag.id} value={tag.id}>
                {tag.name} ({tag.poiCount})
              </option>
            ))}
          </select>

          <select
            aria-label="Фильтр по подборке"
            value={collectionId}
            onChange={(e) => {
              setCollectionId(e.target.value);
              setOffset(0);
            }}
          >
            <option value="">Все подборки</option>
            {collections.map((col) => (
              <option key={col.id} value={col.id}>
                {col.title}
              </option>
            ))}
          </select>

          <label className="checkbox-inline">
            <input
              type="checkbox"
              checked={includeInactive}
              onChange={(e) => {
                setIncludeInactive(e.target.checked);
                setOffset(0);
              }}
            />
            <span>Показывать скрытые</span>
          </label>

          <button type="submit" className="btn btn-secondary">
            Найти
          </button>
        </form>
      </section>

      {error && (
        <div className="alert alert-error" role="alert">
          {error}
        </div>
      )}

      <section className="card">
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Фото</th>
                <th>Точка</th>
                <th>Координаты / Адрес</th>
                <th>Визит / Награда</th>
                <th>Теги и подборки</th>
                <th>Метрики</th>
                <th>Статус</th>
                <th>Действия</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={8} className="table-empty">
                    Загрузка каталога POI...
                  </td>
                </tr>
              ) : pois.length > 0 ? (
                pois.map((poi) => (
                  <tr key={poi.id}>
                    <td>
                      <AuthImage
                        src={poi.imageFullUrl || poi.imageUrl}
                        alt={poi.title}
                        className="thumb-img"
                      />
                    </td>
                    <td>
                      <Link to={`/pois/${poi.id}`} className="table-link">
                        {poi.title}
                      </Link>
                      <div className="cell-sub">{poi.id}</div>
                      {poi.shortDescription && (
                        <div className="cell-desc">{poi.shortDescription}</div>
                      )}
                    </td>
                    <td>
                      <div className="mono-text">
                        {poi.latitude.toFixed(4)}, {poi.longitude.toFixed(4)}
                      </div>
                      <div className="cell-sub">{poi.address || 'Адрес не указан'}</div>
                    </td>
                    <td>
                      <div>{poi.visitDurationMin} мин</div>
                      <div className="cell-sub">+{poi.pointsReward} баллов</div>
                    </td>
                    <td>
                      <div className="chips-wrap">
                        {poi.tagIds.map((tid) => (
                          <span key={tid} className="chip">
                            {tagNameMap.get(tid) || tid}
                          </span>
                        ))}
                      </div>
                      {poi.collections.length > 0 && (
                        <div className="cell-sub">
                          {poi.collections.map((c) => c.collectionTitle).join(', ')}
                        </div>
                      )}
                    </td>
                    <td>
                      <div>{poi.viewsCount} просм.</div>
                      <div className="cell-sub">
                        {poi.checkInsCount} чек. · ★ {formatRating(poi.averageRating, poi.ratingsCount)}
                      </div>
                    </td>
                    <td>
                      <StatusBadge active={poi.isActive} />
                    </td>
                    <td>
                      <div className="row-actions">
                        <Link
                          to={`/pois/${poi.id}`}
                          className="btn btn-secondary btn-xs"
                          title="Редактировать"
                        >
                          <Pencil size={14} />
                        </Link>
                        {poi.isActive && (
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            title="Скрыть (soft delete)"
                            onClick={() => setDeleteTarget({ poi, soft: true })}
                          >
                            <EyeOff size={14} />
                          </button>
                        )}
                        <button
                          type="button"
                          className="btn btn-danger btn-xs"
                          title="Удалить навсегда"
                          onClick={() => setDeleteTarget({ poi, soft: false })}
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={8} className="table-empty">
                    Точки по заданным фильтрам не найдены
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {total > PAGE_SIZE && (
          <div className="pagination-row">
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              disabled={offset === 0}
              onClick={() => setOffset(Math.max(0, offset - PAGE_SIZE))}
            >
              Назад
            </button>
            <span className="pagination-info">
              {offset + 1}–{Math.min(offset + PAGE_SIZE, total)} из {total}
            </span>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              disabled={offset + PAGE_SIZE >= total}
              onClick={() => setOffset(offset + PAGE_SIZE)}
            >
              Вперёд
            </button>
          </div>
        )}
      </section>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title={
          deleteTarget?.soft ? 'Скрыть точку (soft delete)?' : 'Удалить точку навсегда?'
        }
        description={
          deleteTarget?.soft
            ? `Точка «${deleteTarget.poi.title}» получит статус isActive = false и перестанет отображаться в приложении.`
            : `Точка «${deleteTarget?.poi.title}» (${deleteTarget?.poi.id}) и её неиспользуемое изображение будут полностью удалены из БД и хранилища.`
        }
        confirmLabel={deleteTarget?.soft ? 'Скрыть' : 'Удалить'}
        danger={!deleteTarget?.soft}
        busy={deleting}
        onCancel={() => setDeleteTarget(null)}
        onConfirm={handleConfirmDelete}
      />
    </div>
  );
};
