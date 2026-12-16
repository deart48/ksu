import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { EyeOff, Pencil, Plus, Trash2 } from 'lucide-react';
import { AuthImage } from '../components/AuthImage';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { StatusBadge } from '../components/StatusBadge';
import { apiClient, ApiError } from '../lib/apiClient';
import type { AdminCollectionDto } from '../types/api';

const DIFFICULTY_LABELS: Record<string, string> = {
  easy: 'Лёгкий',
  medium: 'Средний',
  hard: 'Сложный',
};

export const CollectionsPage: React.FC = () => {
  const [collections, setCollections] = useState<AdminCollectionDto[]>([]);
  const [includeInactive, setIncludeInactive] = useState(true);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<{
    col: AdminCollectionDto;
    soft: boolean;
  } | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadCollections = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await apiClient.listCollections(includeInactive);
      setCollections(data);
    } catch (err) {
      setError(
        err instanceof ApiError ? err.message : 'Ошибка загрузки подборок'
      );
    } finally {
      setLoading(false);
    }
  }, [includeInactive]);

  useEffect(() => {
    void loadCollections();
  }, [loadCollections]);

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    try {
      await apiClient.deleteCollection(deleteTarget.col.id, deleteTarget.soft);
      setDeleteTarget(null);
      await loadCollections();
    } catch (err) {
      setError(
        err instanceof ApiError ? err.message : 'Ошибка удаления подборки'
      );
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Подборки и квесты</h1>
          <p className="page-subtitle">Всего подборок: {collections.length}</p>
        </div>
        <div className="page-actions">
          <label className="checkbox-inline">
            <input
              type="checkbox"
              checked={includeInactive}
              onChange={(e) => setIncludeInactive(e.target.checked)}
            />
            <span>Показывать скрытые</span>
          </label>
          <Link to="/collections/new" className="btn btn-primary">
            <Plus size={16} />
            <span>Создать подборку</span>
          </Link>
        </div>
      </div>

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
                <th>Обложка</th>
                <th>Подборка</th>
                <th>Цвет / Сложность</th>
                <th>Время / Квест</th>
                <th>Точек</th>
                <th>Порядок</th>
                <th>Статус</th>
                <th>Действия</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={8} className="table-empty">
                    Загрузка подборок...
                  </td>
                </tr>
              ) : collections.length > 0 ? (
                collections.map((col) => (
                  <tr key={col.id}>
                    <td>
                      <AuthImage
                        src={col.imageFullUrl || col.imageUrl}
                        alt={col.title}
                        className="thumb-img"
                      />
                    </td>
                    <td>
                      <Link to={`/collections/${col.id}`} className="table-link">
                        {col.title}
                      </Link>
                      <div className="cell-sub">{col.id}</div>
                      {col.description && (
                        <div className="cell-desc">{col.description}</div>
                      )}
                    </td>
                    <td>
                      <div className="color-label">
                        <span
                          className="color-dot"
                          style={{ backgroundColor: col.color }}
                        />
                        <span className="mono-text">{col.color}</span>
                      </div>
                      <div className="cell-sub">
                        {DIFFICULTY_LABELS[col.difficulty] || col.difficulty}
                      </div>
                    </td>
                    <td>
                      <div>{col.estimatedTimeMinutes} мин</div>
                      <div className="cell-sub">
                        {col.isQuest ? 'Квест' : 'Подборка'}
                      </div>
                    </td>
                    <td>
                      {col.activePois} / {col.totalPois}
                    </td>
                    <td>#{col.orderIndex}</td>
                    <td>
                      <StatusBadge active={col.isActive} />
                    </td>
                    <td>
                      <div className="row-actions">
                        <Link
                          to={`/collections/${col.id}`}
                          className="btn btn-secondary btn-xs"
                          title="Редактировать"
                        >
                          <Pencil size={14} />
                        </Link>
                        {col.isActive && (
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            title="Скрыть (soft delete)"
                            onClick={() => setDeleteTarget({ col, soft: true })}
                          >
                            <EyeOff size={14} />
                          </button>
                        )}
                        <button
                          type="button"
                          className="btn btn-danger btn-xs"
                          title="Удалить навсегда"
                          onClick={() => setDeleteTarget({ col, soft: false })}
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
                    Подборки не найдены
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title={
          deleteTarget?.soft
            ? 'Скрыть подборку (soft delete)?'
            : 'Удалить подборку навсегда?'
        }
        description={
          deleteTarget?.soft
            ? `Подборка «${deleteTarget.col.title}» будет скрыта (isActive = false).`
            : `Подборка «${deleteTarget?.col.title}» (${deleteTarget?.col.id}) и её связи collection_poi будут удалены.`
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
