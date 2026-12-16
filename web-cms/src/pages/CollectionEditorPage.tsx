import React, { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowDown,
  ArrowLeft,
  ArrowUp,
  Plus,
  Save,
  Trash2,
  Upload,
} from 'lucide-react';
import { AuthImage } from '../components/AuthImage';
import { StatusBadge } from '../components/StatusBadge';
import { apiClient, ApiError } from '../lib/apiClient';
import type {
  AdminCollectionDetailDto,
  AdminCollectionPoiItemDto,
  AdminPoiDto,
} from '../types/api';

interface CollectionFormState {
  id: string;
  title: string;
  description: string;
  imageUrl: string;
  imagePreviewSrc: string;
  iconUrl: string;
  iconPreviewSrc: string;
  color: string;
  difficulty: 'easy' | 'medium' | 'hard';
  estimatedTimeMinutes: number;
  orderIndex: number;
  isQuest: boolean;
  isActive: boolean;
}

const DEFAULT_FORM: CollectionFormState = {
  id: '',
  title: '',
  description: '',
  imageUrl: '',
  imagePreviewSrc: '',
  iconUrl: '',
  iconPreviewSrc: '',
  color: '#FF9898',
  difficulty: 'medium',
  estimatedTimeMinutes: 90,
  orderIndex: 0,
  isQuest: true,
  isActive: true,
};

function detailToForm(detail: AdminCollectionDetailDto): CollectionFormState {
  const c = detail.collection;
  const diff =
    c.difficulty === 'easy' || c.difficulty === 'hard' ? c.difficulty : 'medium';
  return {
    id: c.id,
    title: c.title,
    description: c.description ?? '',
    imageUrl: c.imageUrl ?? '',
    imagePreviewSrc: c.imageFullUrl || c.imageUrl || '',
    iconUrl: c.iconUrl ?? '',
    iconPreviewSrc: c.iconFullUrl || c.iconUrl || '',
    color: c.color || '#FFD54F',
    difficulty: diff,
    estimatedTimeMinutes: c.estimatedTimeMinutes,
    orderIndex: c.orderIndex,
    isQuest: c.isQuest,
    isActive: c.isActive,
  };
}

export const CollectionEditorPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const isNew = !id || id === 'new';
  const navigate = useNavigate();

  const [form, setForm] = useState<CollectionFormState>(DEFAULT_FORM);
  const [orderedPois, setOrderedPois] = useState<AdminCollectionPoiItemDto[]>([]);
  const [allPois, setAllPois] = useState<AdminPoiDto[]>([]);
  const [poiSearch, setPoiSearch] = useState('');
  const [selectedPoiId, setSelectedPoiId] = useState('');

  const [loading, setLoading] = useState(true);
  const [savingMeta, setSavingMeta] = useState(false);
  const [savingPois, setSavingPois] = useState(false);
  const [uploadingKind, setUploadingKind] = useState<'image' | 'icon' | null>(null);
  const [poisDirty, setPoisDirty] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);

    Promise.all([
      apiClient.listPois({ includeInactive: true, limit: 500, offset: 0 }),
      isNew ? Promise.resolve(null) : apiClient.getCollection(id!),
    ])
      .then(([poiList, detail]) => {
        if (!active) return;
        setAllPois(poiList.items);
        if (detail) {
          setForm(detailToForm(detail));
          setOrderedPois(
            [...detail.pois].sort((a, b) => a.orderIndex - b.orderIndex)
          );
          setPoisDirty(false);
        } else {
          setForm(DEFAULT_FORM);
          setOrderedPois([]);
          setPoisDirty(false);
        }
      })
      .catch((err) => {
        if (!active) return;
        setError(
          err instanceof ApiError ? err.message : 'Не удалось загрузить подборку'
        );
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [id, isNew]);

  const availablePois = useMemo(() => {
    const usedIds = new Set(orderedPois.map((p) => p.poiId));
    const q = poiSearch.trim().toLowerCase();
    return allPois.filter((poi) => {
      if (usedIds.has(poi.id)) return false;
      if (!q) return true;
      return (
        poi.title.toLowerCase().includes(q) ||
        poi.id.toLowerCase().includes(q) ||
        (poi.address ?? '').toLowerCase().includes(q)
      );
    });
  }, [allPois, orderedPois, poiSearch]);

  const handleUpload = async (
    kind: 'image' | 'icon',
    e: React.ChangeEvent<HTMLInputElement>
  ) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    setUploadingKind(kind);
    setError(null);
    setNotice(null);
    try {
      const uploaded = isNew
        ? await apiClient.uploadGenericMedia(file, 'quests')
        : await apiClient.uploadCollectionImage(id!, file, kind);

      setForm((prev) =>
        kind === 'image'
          ? {
              ...prev,
              imageUrl: uploaded.relativePath,
              imagePreviewSrc: uploaded.fullUrl || uploaded.relativePath,
            }
          : {
              ...prev,
              iconUrl: uploaded.relativePath,
              iconPreviewSrc: uploaded.fullUrl || uploaded.relativePath,
            }
      );
      setNotice(kind === 'image' ? 'Обложка загружена' : 'Иконка загружена');
    } catch (err) {
      setError(
        err instanceof ApiError ? err.message : 'Ошибка загрузки изображения'
      );
    } finally {
      setUploadingKind(null);
    }
  };

  const handleSaveMeta = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setNotice(null);

    if (!form.title.trim()) {
      setError('Укажите название подборки');
      return;
    }

    setSavingMeta(true);
    try {
      if (isNew) {
        const created = await apiClient.createCollection({
          id: form.id.trim() || null,
          title: form.title.trim(),
          description: form.description.trim() || null,
          imageUrl: form.imageUrl.trim() || null,
          iconUrl: form.iconUrl.trim() || null,
          color: form.color.trim() || '#FFD54F',
          difficulty: form.difficulty,
          estimatedTimeMinutes: Math.max(0, Math.round(form.estimatedTimeMinutes)),
          orderIndex: Math.round(form.orderIndex),
          isQuest: form.isQuest,
          isActive: form.isActive,
          poiIds: orderedPois.map((p) => p.poiId),
        });
        navigate(`/collections/${created.collection.id}`, { replace: true });
      } else {
        const updated = await apiClient.updateCollection(id!, {
          title: form.title.trim(),
          description: form.description.trim() || null,
          imageUrl: form.imageUrl.trim() || null,
          iconUrl: form.iconUrl.trim() || null,
          color: form.color.trim() || '#FFD54F',
          difficulty: form.difficulty,
          estimatedTimeMinutes: Math.max(0, Math.round(form.estimatedTimeMinutes)),
          orderIndex: Math.round(form.orderIndex),
          isQuest: form.isQuest,
          isActive: form.isActive,
        });
        setForm(detailToForm(updated));
        setNotice('Параметры подборки сохранены');
      }
    } catch (err) {
      setError(
        err instanceof ApiError ? err.message : 'Ошибка сохранения подборки'
      );
    } finally {
      setSavingMeta(false);
    }
  };

  const handleAddPoi = () => {
    const targetId = selectedPoiId || availablePois[0]?.id;
    if (!targetId) return;
    const found = allPois.find((p) => p.id === targetId);
    if (!found) return;

    setOrderedPois((prev) => [
      ...prev,
      {
        poiId: found.id,
        title: found.title,
        shortDescription: found.shortDescription,
        latitude: found.latitude,
        longitude: found.longitude,
        imageUrl: found.imageUrl,
        imageFullUrl: found.imageFullUrl,
        visitDurationMin: found.visitDurationMin,
        pointsReward: found.pointsReward,
        isActive: found.isActive,
        orderIndex: prev.length,
      },
    ]);
    setSelectedPoiId('');
    setPoisDirty(true);
  };

  const movePoi = (index: number, delta: -1 | 1) => {
    const nextIndex = index + delta;
    if (nextIndex < 0 || nextIndex >= orderedPois.length) return;
    setOrderedPois((prev) => {
      const copy = [...prev];
      const [moved] = copy.splice(index, 1);
      copy.splice(nextIndex, 0, moved);
      return copy.map((item, idx) => ({ ...item, orderIndex: idx }));
    });
    setPoisDirty(true);
  };

  const removePoi = (poiId: string) => {
    setOrderedPois((prev) =>
      prev
        .filter((item) => item.poiId !== poiId)
        .map((item, idx) => ({ ...item, orderIndex: idx }))
    );
    setPoisDirty(true);
  };

  const handleSavePoisOrder = async () => {
    if (isNew) return;
    setSavingPois(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await apiClient.replaceCollectionPois(id!, {
        items: orderedPois.map((item, idx) => ({
          poiId: item.poiId,
          orderIndex: idx,
        })),
      });
      setOrderedPois(
        [...updated.pois].sort((a, b) => a.orderIndex - b.orderIndex)
      );
      setPoisDirty(false);
      setNotice('Состав и порядок точек подборки сохранены');
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Ошибка сохранения порядка точек'
      );
    } finally {
      setSavingPois(false);
    }
  };

  if (loading) {
    return (
      <div className="page">
        <div className="card">Загрузка редактора подборки...</div>
      </div>
    );
  }

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <Link to="/collections" className="back-link">
            <ArrowLeft size={16} /> Назад к подборкам
          </Link>
          <h1>
            {isNew ? 'Новая подборка' : `Подборка: ${form.title || id}`}
          </h1>
        </div>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          {error}
        </div>
      )}
      {notice && (
        <div className="alert alert-success" role="status">
          {notice}
        </div>
      )}

      <div className="editor-grid">
        <form onSubmit={handleSaveMeta} className="editor-main">
          <section className="card form-stack">
            <h2>Параметры подборки</h2>

            {isNew && (
              <label className="field">
                <span>ID подборки (slug, опционально)</span>
                <input
                  type="text"
                  placeholder="petrovsky_walk"
                  value={form.id}
                  onChange={(e) => setForm({ ...form, id: e.target.value })}
                />
              </label>
            )}

            <label className="field">
              <span>Название *</span>
              <input
                type="text"
                required
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
              />
            </label>

            <label className="field">
              <span>Описание</span>
              <textarea
                rows={4}
                value={form.description}
                onChange={(e) =>
                  setForm({ ...form, description: e.target.value })
                }
              />
            </label>

            <div className="two-col-fields">
              <label className="field">
                <span>Цвет (#RRGGBB)</span>
                <div className="color-input-row">
                  <input
                    type="color"
                    value={
                      /^#[0-9A-Fa-f]{6}$/.test(form.color)
                        ? form.color
                        : '#FFD54F'
                    }
                    onChange={(e) => setForm({ ...form, color: e.target.value })}
                  />
                  <input
                    type="text"
                    value={form.color}
                    onChange={(e) => setForm({ ...form, color: e.target.value })}
                  />
                </div>
              </label>

              <label className="field">
                <span>Сложность</span>
                <select
                  value={form.difficulty}
                  onChange={(e) =>
                    setForm({
                      ...form,
                      difficulty: e.target.value as 'easy' | 'medium' | 'hard',
                    })
                  }
                >
                  <option value="easy">easy (Лёгкий)</option>
                  <option value="medium">medium (Средний)</option>
                  <option value="hard">hard (Сложный)</option>
                </select>
              </label>
            </div>

            <div className="two-col-fields">
              <label className="field">
                <span>Оценочное время (мин)</span>
                <input
                  type="number"
                  min={0}
                  value={form.estimatedTimeMinutes}
                  onChange={(e) =>
                    setForm({
                      ...form,
                      estimatedTimeMinutes: Number(e.target.value),
                    })
                  }
                />
              </label>

              <label className="field">
                <span>Порядок сортировки (orderIndex)</span>
                <input
                  type="number"
                  value={form.orderIndex}
                  onChange={(e) =>
                    setForm({ ...form, orderIndex: Number(e.target.value) })
                  }
                />
              </label>
            </div>

            <div className="two-col-fields">
              <label className="checkbox-inline">
                <input
                  type="checkbox"
                  checked={form.isQuest}
                  onChange={(e) =>
                    setForm({ ...form, isQuest: e.target.checked })
                  }
                />
                <span>Квест (isQuest)</span>
              </label>

              <label className="checkbox-inline">
                <input
                  type="checkbox"
                  checked={form.isActive}
                  onChange={(e) =>
                    setForm({ ...form, isActive: e.target.checked })
                  }
                />
                <span>Активна (isActive)</span>
              </label>
            </div>

            <button
              type="submit"
              className="btn btn-primary"
              disabled={savingMeta}
            >
              <Save size={16} />
              <span>
                {savingMeta
                  ? 'Сохранение...'
                  : isNew
                    ? 'Создать подборку'
                    : 'Сохранить параметры'}
              </span>
            </button>
          </section>

          <section className="card form-stack">
            <div className="card-header">
              <div>
                <h2>Точки в подборке ({orderedPois.length})</h2>
                <p className="card-subtitle">
                  Упорядоченный список маршрута <code>collection_poi</code>
                </p>
              </div>
              {!isNew && (
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={handleSavePoisOrder}
                  disabled={savingPois}
                >
                  <Save size={14} />
                  <span>
                    {savingPois
                      ? 'Сохранение...'
                      : poisDirty
                        ? 'Сохранить порядок *'
                        : 'Сохранить порядок'}
                  </span>
                </button>
              )}
            </div>

            <div className="poi-add-bar">
              <input
                type="search"
                placeholder="Фильтр доступных POI..."
                value={poiSearch}
                onChange={(e) => setPoiSearch(e.target.value)}
              />
              <select
                aria-label="Выбрать POI для добавления"
                value={selectedPoiId || availablePois[0]?.id || ''}
                onChange={(e) => setSelectedPoiId(e.target.value)}
              >
                {availablePois.length === 0 ? (
                  <option value="">Нет доступных точек</option>
                ) : (
                  availablePois.map((poi) => (
                    <option key={poi.id} value={poi.id}>
                      {poi.title} ({poi.id})
                    </option>
                  ))
                )}
              </select>
              <button
                type="button"
                className="btn btn-secondary"
                disabled={availablePois.length === 0}
                onClick={handleAddPoi}
              >
                <Plus size={15} />
                <span>Добавить</span>
              </button>
            </div>

            {orderedPois.length === 0 ? (
              <div className="empty-state-box">
                В подборке пока нет точек. Добавьте их из списка выше.
              </div>
            ) : (
              <ol className="ordered-poi-list">
                {orderedPois.map((item, idx) => (
                  <li key={item.poiId} className="ordered-poi-item">
                    <span className="order-badge">#{idx + 1}</span>
                    <AuthImage
                      src={item.imageFullUrl || item.imageUrl}
                      alt={item.title}
                      className="thumb-img-sm"
                    />
                    <div className="ordered-poi-info">
                      <Link to={`/pois/${item.poiId}`} className="table-link">
                        {item.title}
                      </Link>
                      <div className="cell-sub">
                        {item.poiId} · {item.visitDurationMin} мин · +
                        {item.pointsReward} б.
                      </div>
                    </div>
                    <StatusBadge active={item.isActive} />
                    <div className="row-actions">
                      <button
                        type="button"
                        className="btn btn-secondary btn-xs"
                        aria-label={`Поднять ${item.title} выше`}
                        disabled={idx === 0}
                        onClick={() => movePoi(idx, -1)}
                      >
                        <ArrowUp size={14} />
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary btn-xs"
                        aria-label={`Опустить ${item.title} ниже`}
                        disabled={idx === orderedPois.length - 1}
                        onClick={() => movePoi(idx, 1)}
                      >
                        <ArrowDown size={14} />
                      </button>
                      <button
                        type="button"
                        className="btn btn-danger btn-xs"
                        aria-label={`Удалить ${item.title} из подборки`}
                        onClick={() => removePoi(item.poiId)}
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  </li>
                ))}
              </ol>
            )}
          </section>
        </form>

        <div className="editor-side">
          <section className="card form-stack">
            <h2>Обложка (image)</h2>
            <AuthImage
              src={form.imagePreviewSrc || form.imageUrl}
              alt={form.title || 'Обложка'}
              className="editor-preview-img"
            />
            <label className="btn btn-secondary btn-full upload-btn">
              <Upload size={16} />
              <span>
                {uploadingKind === 'image' ? 'Загрузка...' : 'Загрузить обложку'}
              </span>
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp,image/gif"
                onChange={(e) => handleUpload('image', e)}
                disabled={uploadingKind !== null}
                hidden
              />
            </label>
            <label className="field">
              <span>Путь обложки (`imageUrl`)</span>
              <input
                type="text"
                value={form.imageUrl}
                onChange={(e) =>
                  setForm({
                    ...form,
                    imageUrl: e.target.value,
                    imagePreviewSrc: e.target.value,
                  })
                }
              />
            </label>
          </section>

          <section className="card form-stack">
            <h2>Иконка (icon)</h2>
            <AuthImage
              src={form.iconPreviewSrc || form.iconUrl}
              alt="Иконка подборки"
              className="editor-preview-icon"
              placeholderText="Нет иконки"
            />
            <label className="btn btn-secondary btn-full upload-btn">
              <Upload size={16} />
              <span>
                {uploadingKind === 'icon' ? 'Загрузка...' : 'Загрузить иконку'}
              </span>
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp,image/gif"
                onChange={(e) => handleUpload('icon', e)}
                disabled={uploadingKind !== null}
                hidden
              />
            </label>
            <label className="field">
              <span>Путь иконки (`iconUrl`)</span>
              <input
                type="text"
                value={form.iconUrl}
                onChange={(e) =>
                  setForm({
                    ...form,
                    iconUrl: e.target.value,
                    iconPreviewSrc: e.target.value,
                  })
                }
              />
            </label>
          </section>
        </div>
      </div>
    </div>
  );
};
