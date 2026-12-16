import React, { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Save, Upload } from 'lucide-react';
import { AuthImage } from '../components/AuthImage';
import { CoordinatePicker } from '../components/CoordinatePicker';
import { apiClient, ApiError } from '../lib/apiClient';
import type { AdminCollectionDto, AdminPoiDto, TagDto } from '../types/api';

interface PoiFormState {
  id: string;
  title: string;
  shortDescription: string;
  description: string;
  address: string;
  latitude: number;
  longitude: number;
  visitDurationMin: number;
  pointsReward: number;
  isActive: boolean;
  imageUrl: string;
  imagePreviewSrc: string;
  audioUrl: string;
  tagIds: string[];
  collectionId: string;
  orderIndex: number;
}

const DEFAULT_FORM: PoiFormState = {
  id: '',
  title: '',
  shortDescription: '',
  description: '',
  address: '',
  latitude: 51.6686,
  longitude: 39.2115,
  visitDurationMin: 30,
  pointsReward: 20,
  isActive: true,
  imageUrl: '',
  imagePreviewSrc: '',
  audioUrl: '',
  tagIds: [],
  collectionId: '',
  orderIndex: 0,
};

function poiToForm(poi: AdminPoiDto): PoiFormState {
  return {
    id: poi.id,
    title: poi.title,
    shortDescription: poi.shortDescription ?? '',
    description: poi.description,
    address: poi.address ?? '',
    latitude: poi.latitude,
    longitude: poi.longitude,
    visitDurationMin: poi.visitDurationMin,
    pointsReward: poi.pointsReward,
    isActive: poi.isActive,
    imageUrl: poi.imageUrl ?? '',
    imagePreviewSrc: poi.imageFullUrl || poi.imageUrl || '',
    audioUrl: poi.audioUrl ?? '',
    tagIds: poi.tagIds,
    collectionId: '',
    orderIndex: 0,
  };
}

export const PoiEditorPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const isNew = !id || id === 'new';
  const navigate = useNavigate();

  const [form, setForm] = useState<PoiFormState>(DEFAULT_FORM);
  const [tags, setTags] = useState<TagDto[]>([]);
  const [collections, setCollections] = useState<AdminCollectionDto[]>([]);
  const [poiMeta, setPoiMeta] = useState<AdminPoiDto | null>(null);

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);

    const loadAll = async () => {
      try {
        const [loadedTags, loadedCollections, loadedPoi] = await Promise.all([
          apiClient.listTags(),
          apiClient.listCollections(true),
          isNew ? Promise.resolve(null) : apiClient.getPoi(id!),
        ]);
        if (!active) return;
        setTags(loadedTags);
        setCollections(loadedCollections);
        if (loadedPoi) {
          setPoiMeta(loadedPoi);
          setForm(poiToForm(loadedPoi));
        } else {
          setPoiMeta(null);
          setForm(DEFAULT_FORM);
        }
      } catch (err) {
        if (!active) return;
        setError(err instanceof ApiError ? err.message : 'Ошибка загрузки формы POI');
      } finally {
        if (active) setLoading(false);
      }
    };

    void loadAll();
    return () => {
      active = false;
    };
  }, [id, isNew]);

  const toggleTag = (tagId: string) => {
    setForm((prev) => {
      const exists = prev.tagIds.includes(tagId);
      return {
        ...prev,
        tagIds: exists
          ? prev.tagIds.filter((t) => t !== tagId)
          : [...prev.tagIds, tagId],
      };
    });
  };

  const handleImageUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    setUploading(true);
    setError(null);
    setNotice(null);
    try {
      const uploaded = isNew
        ? await apiClient.uploadGenericMedia(file, 'points')
        : await apiClient.uploadPoiImage(id!, file);

      setForm((prev) => ({
        ...prev,
        imageUrl: uploaded.relativePath,
        imagePreviewSrc: uploaded.fullUrl || uploaded.relativePath,
      }));
      setNotice('Изображение успешно загружено');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Не удалось загрузить фото');
    } finally {
      setUploading(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setNotice(null);

    if (!form.title.trim()) {
      setError('Укажите название POI');
      return;
    }
    if (!form.description.trim()) {
      setError('Укажите описание POI');
      return;
    }

    setSaving(true);
    try {
      const payload = {
        id: isNew && form.id.trim() ? form.id.trim() : null,
        title: form.title.trim(),
        shortDescription: form.shortDescription.trim() || null,
        description: form.description.trim(),
        address: form.address.trim() || null,
        latitude: form.latitude,
        longitude: form.longitude,
        imageUrl: form.imageUrl.trim() || null,
        audioUrl: form.audioUrl.trim() || null,
        visitDurationMin: Math.max(0, Math.round(form.visitDurationMin)),
        pointsReward: Math.max(0, Math.round(form.pointsReward)),
        isActive: form.isActive,
        tagIds: form.tagIds,
        collectionId: isNew && form.collectionId ? form.collectionId : null,
        orderIndex: isNew && form.collectionId ? form.orderIndex : 0,
      };

      if (isNew) {
        const created = await apiClient.createPoi(payload);
        navigate(`/pois/${created.id}`, { replace: true });
      } else {
        const updated = await apiClient.updatePoi(id!, payload);
        setPoiMeta(updated);
        setForm(poiToForm(updated));
        setNotice('Изменения POI сохранены');
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка сохранения POI');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="page">
        <div className="card">Загрузка редактора POI...</div>
      </div>
    );
  }

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <Link to="/pois" className="back-link">
            <ArrowLeft size={16} /> Назад к каталогу POI
          </Link>
          <h1>{isNew ? 'Новая точка (POI)' : `Редактирование: ${form.title || id}`}</h1>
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

      <form onSubmit={handleSubmit} className="editor-grid">
        <div className="editor-main">
          <section className="card form-stack">
            <h2>Основная информация</h2>

            {isNew && (
              <label className="field">
                <span>ID точки (опционально)</span>
                <input
                  type="text"
                  placeholder="Оставьте пустым для UUID или укажите slug (например arch_40)"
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
              <span>Краткое описание</span>
              <input
                type="text"
                value={form.shortDescription}
                onChange={(e) => setForm({ ...form, shortDescription: e.target.value })}
              />
            </label>

            <label className="field">
              <span>Полное описание *</span>
              <textarea
                rows={5}
                required
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
              />
            </label>

            <label className="field">
              <span>Адрес</span>
              <input
                type="text"
                placeholder="ул. Софьи Перовской, 9"
                value={form.address}
                onChange={(e) => setForm({ ...form, address: e.target.value })}
              />
            </label>

            <div className="two-col-fields">
              <label className="field">
                <span>Рекомендуемое время визита (мин)</span>
                <input
                  type="number"
                  min={0}
                  value={form.visitDurationMin}
                  onChange={(e) =>
                    setForm({ ...form, visitDurationMin: Number(e.target.value) })
                  }
                />
              </label>

              <label className="field">
                <span>Награда за чекин (баллы)</span>
                <input
                  type="number"
                  min={0}
                  value={form.pointsReward}
                  onChange={(e) =>
                    setForm({ ...form, pointsReward: Number(e.target.value) })
                  }
                />
              </label>
            </div>

            <label className="checkbox-inline">
              <input
                type="checkbox"
                checked={form.isActive}
                onChange={(e) => setForm({ ...form, isActive: e.target.checked })}
              />
              <span>Точка активна (отображается пользователям)</span>
            </label>
          </section>

          <section className="card form-stack">
            <h2>Координаты на карте</h2>
            <CoordinatePicker
              latitude={form.latitude}
              longitude={form.longitude}
              onChange={(lat, lng) =>
                setForm((prev) => ({ ...prev, latitude: lat, longitude: lng }))
              }
            />
          </section>
        </div>

        <div className="editor-side">
          <section className="card form-stack">
            <h2>Фотография объекта</h2>
            <AuthImage
              src={form.imagePreviewSrc || form.imageUrl}
              alt={form.title || 'Превью POI'}
              className="editor-preview-img"
            />
            <label className="btn btn-secondary btn-full upload-btn">
              <Upload size={16} />
              <span>{uploading ? 'Загрузка...' : 'Загрузить фото'}</span>
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp,image/gif"
                onChange={handleImageUpload}
                disabled={uploading}
                hidden
              />
            </label>
            <label className="field">
              <span>Относительный путь (`imageUrl`)</span>
              <input
                type="text"
                placeholder="points/example.jpg"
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
            <h2>Теги рекомендателя</h2>
            {tags.length === 0 ? (
              <p className="field-hint">Теги пока не созданы.</p>
            ) : (
              <div className="tag-checkbox-grid">
                {tags.map((tag) => {
                  const checked = form.tagIds.includes(tag.id);
                  return (
                    <label
                      key={tag.id}
                      className={`tag-pill-toggle ${checked ? 'tag-pill-active' : ''}`}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleTag(tag.id)}
                      />
                      <span>{tag.name}</span>
                    </label>
                  );
                })}
              </div>
            )}
          </section>

          {isNew ? (
            <section className="card form-stack">
              <h2>Привязка к подборке (опционально)</h2>
              <label className="field">
                <span>Подборка</span>
                <select
                  value={form.collectionId}
                  onChange={(e) => setForm({ ...form, collectionId: e.target.value })}
                >
                  <option value="">Без подборки</option>
                  {collections.map((col) => (
                    <option key={col.id} value={col.id}>
                      {col.title}
                    </option>
                  ))}
                </select>
              </label>
              {form.collectionId && (
                <label className="field">
                  <span>Порядковый индекс (orderIndex)</span>
                  <input
                    type="number"
                    min={0}
                    value={form.orderIndex}
                    onChange={(e) =>
                      setForm({ ...form, orderIndex: Number(e.target.value) })
                    }
                  />
                </label>
              )}
            </section>
          ) : (
            poiMeta &&
            poiMeta.collections.length > 0 && (
              <section className="card form-stack">
                <h2>Входит в подборки</h2>
                <ul className="plain-list">
                  {poiMeta.collections.map((c) => (
                    <li key={c.collectionId}>
                      <Link to={`/collections/${c.collectionId}`} className="table-link">
                        {c.collectionTitle}
                      </Link>{' '}
                      <span className="cell-sub">(позиция #{c.orderIndex + 1})</span>
                    </li>
                  ))}
                </ul>
              </section>
            )
          )}

          <button type="submit" className="btn btn-primary btn-full" disabled={saving}>
            <Save size={16} />
            <span>{saving ? 'Сохранение...' : isNew ? 'Создать POI' : 'Сохранить POI'}</span>
          </button>
        </div>
      </form>
    </div>
  );
};
