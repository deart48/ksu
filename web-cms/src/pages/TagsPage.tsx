import React, { useCallback, useEffect, useState } from 'react';
import { Pencil, Plus, Save, Trash2, X } from 'lucide-react';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { apiClient, ApiError } from '../lib/apiClient';
import type { TagDto } from '../types/api';

interface TagDraft {
  id: string;
  name: string;
  slug: string;
  category: string;
}

const EMPTY_DRAFT: TagDraft = { id: '', name: '', slug: '', category: '' };

export const TagsPage: React.FC = () => {
  const [tags, setTags] = useState<TagDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [createDraft, setCreateDraft] = useState<TagDraft>(EMPTY_DRAFT);
  const [creating, setCreating] = useState(false);

  const [editingId, setEditingId] = useState<string | null>(null);
  const [editDraft, setEditDraft] = useState<TagDraft>(EMPTY_DRAFT);
  const [savingEdit, setSavingEdit] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<TagDto | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadTags = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await apiClient.listTags();
      setTags(data);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка загрузки тегов');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadTags();
  }, [loadTags]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!createDraft.name.trim()) return;
    setCreating(true);
    setError(null);
    setNotice(null);
    try {
      await apiClient.createTag({
        id: createDraft.id.trim() || null,
        name: createDraft.name.trim(),
        slug: createDraft.slug.trim() || null,
        category: createDraft.category.trim() || null,
      });
      setCreateDraft(EMPTY_DRAFT);
      setNotice('Тег создан');
      await loadTags();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка создания тега');
    } finally {
      setCreating(false);
    }
  };

  const startEdit = (tag: TagDto) => {
    setEditingId(tag.id);
    setEditDraft({
      id: tag.id,
      name: tag.name,
      slug: tag.slug,
      category: tag.category ?? '',
    });
  };

  const handleSaveEdit = async () => {
    if (!editingId || !editDraft.name.trim()) return;
    setSavingEdit(true);
    setError(null);
    setNotice(null);
    try {
      await apiClient.updateTag(editingId, {
        name: editDraft.name.trim(),
        slug: editDraft.slug.trim() || null,
        category: editDraft.category.trim() || null,
      });
      setEditingId(null);
      setNotice('Тег обновлён');
      await loadTags();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка обновления тега');
    } finally {
      setSavingEdit(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    setNotice(null);
    try {
      await apiClient.deleteTag(deleteTarget.id);
      setDeleteTarget(null);
      setNotice('Тег удалён');
      await loadTags();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Ошибка удаления тега');
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Теги рекомендателя</h1>
          <p className="page-subtitle">
            Управление интересами и тегами для гибридного рекомендателя POI
          </p>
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

      <section className="card">
        <h2>Добавить новый тег</h2>
        <form onSubmit={handleCreate} className="tag-create-form">
          <input
            type="text"
            placeholder="Название * (например, История)"
            required
            value={createDraft.name}
            onChange={(e) =>
              setCreateDraft({ ...createDraft, name: e.target.value })
            }
          />
          <input
            type="text"
            placeholder="ID (опционально)"
            value={createDraft.id}
            onChange={(e) =>
              setCreateDraft({ ...createDraft, id: e.target.value })
            }
          />
          <input
            type="text"
            placeholder="Slug (опционально)"
            value={createDraft.slug}
            onChange={(e) =>
              setCreateDraft({ ...createDraft, slug: e.target.value })
            }
          />
          <input
            type="text"
            placeholder="Категория (theme, style...)"
            value={createDraft.category}
            onChange={(e) =>
              setCreateDraft({ ...createDraft, category: e.target.value })
            }
          />
          <button type="submit" className="btn btn-primary" disabled={creating}>
            <Plus size={16} />
            <span>{creating ? 'Создание...' : 'Добавить'}</span>
          </button>
        </form>
      </section>

      <section className="card">
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Название</th>
                <th>Slug</th>
                <th>Категория</th>
                <th>Точек (poiCount)</th>
                <th>Действия</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={6} className="table-empty">
                    Загрузка тегов...
                  </td>
                </tr>
              ) : tags.length > 0 ? (
                tags.map((tag) => {
                  const isEditing = editingId === tag.id;
                  return (
                    <tr key={tag.id}>
                      <td className="mono-text">{tag.id}</td>
                      <td>
                        {isEditing ? (
                          <input
                            type="text"
                            value={editDraft.name}
                            onChange={(e) =>
                              setEditDraft({ ...editDraft, name: e.target.value })
                            }
                          />
                        ) : (
                          tag.name
                        )}
                      </td>
                      <td>
                        {isEditing ? (
                          <input
                            type="text"
                            value={editDraft.slug}
                            onChange={(e) =>
                              setEditDraft({ ...editDraft, slug: e.target.value })
                            }
                          />
                        ) : (
                          <span className="mono-text">{tag.slug}</span>
                        )}
                      </td>
                      <td>
                        {isEditing ? (
                          <input
                            type="text"
                            value={editDraft.category}
                            onChange={(e) =>
                              setEditDraft({
                                ...editDraft,
                                category: e.target.value,
                              })
                            }
                          />
                        ) : (
                          tag.category || '—'
                        )}
                      </td>
                      <td>{tag.poiCount}</td>
                      <td>
                        <div className="row-actions">
                          {isEditing ? (
                            <>
                              <button
                                type="button"
                                className="btn btn-primary btn-xs"
                                disabled={savingEdit}
                                onClick={handleSaveEdit}
                              >
                                <Save size={14} />
                              </button>
                              <button
                                type="button"
                                className="btn btn-secondary btn-xs"
                                onClick={() => setEditingId(null)}
                              >
                                <X size={14} />
                              </button>
                            </>
                          ) : (
                            <>
                              <button
                                type="button"
                                className="btn btn-secondary btn-xs"
                                title="Редактировать"
                                onClick={() => startEdit(tag)}
                              >
                                <Pencil size={14} />
                              </button>
                              <button
                                type="button"
                                className="btn btn-danger btn-xs"
                                title="Удалить"
                                onClick={() => setDeleteTarget(tag)}
                              >
                                <Trash2 size={14} />
                              </button>
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              ) : (
                <tr>
                  <td colSpan={6} className="table-empty">
                    Теги не найдены
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Удалить тег?"
        description={`Тег «${deleteTarget?.name}» (${deleteTarget?.id}) будет удалён и отвязан от всех точек и интересов пользователей.`}
        confirmLabel="Удалить"
        danger
        busy={deleting}
        onCancel={() => setDeleteTarget(null)}
        onConfirm={handleDelete}
      />
    </div>
  );
};
