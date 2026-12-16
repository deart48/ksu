import React, { useCallback, useEffect, useState } from 'react';
import { Upload } from 'lucide-react';
import { AuthImage } from '../components/AuthImage';
import { apiClient, ApiError } from '../lib/apiClient';
import type { AdminAchievementDto } from '../types/api';

export const AchievementsPage: React.FC = () => {
  const [items, setItems] = useState<AdminAchievementDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [uploadingId, setUploadingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadAchievements = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await apiClient.listAchievements();
      setItems(data);
    } catch (err) {
      setError(
        err instanceof ApiError ? err.message : 'Не удалось загрузить достижения'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAchievements();
  }, [loadAchievements]);

  const handleUploadIcon = async (
    achievementId: string,
    e: React.ChangeEvent<HTMLInputElement>
  ) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    setUploadingId(achievementId);
    setError(null);
    setNotice(null);
    try {
      const uploaded = await apiClient.uploadAchievementImage(achievementId, file);
      setItems((prev) =>
        prev.map((a) =>
          a.id === achievementId
            ? {
                ...a,
                iconUrl: uploaded.relativePath,
                iconFullUrl: uploaded.fullUrl,
              }
            : a
        )
      );
      setNotice(`Иконка достижения «${achievementId}» обновлена`);
    } catch (err) {
      setError(
        err instanceof ApiError ? err.message : 'Не удалось загрузить иконку'
      );
    } finally {
      setUploadingId(null);
    }
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Достижения</h1>
          <p className="page-subtitle">
            Просмотр наград и загрузка защищённых иконок в ObjectStorage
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

      {loading ? (
        <div className="card">Загрузка достижений...</div>
      ) : items.length === 0 ? (
        <div className="card">Достижения не найдены.</div>
      ) : (
        <div className="achievements-grid">
          {items.map((item) => (
            <div key={item.id} className="card achievement-card">
              <div className="achievement-head">
                <AuthImage
                  src={item.iconFullUrl || item.iconUrl}
                  alt={item.title}
                  className="achievement-icon"
                  placeholderText="Нет"
                />
                <div>
                  <h3>{item.title}</h3>
                  <div className="cell-sub">{item.id}</div>
                </div>
              </div>

              {item.description && (
                <p className="achievement-desc">{item.description}</p>
              )}

              <div className="achievement-stats">
                <span>Точек: {item.pointsRequired}</span>
                <span>Квестов: {item.questsRequired}</span>
                <span>Награда: +{item.pointsReward} б.</span>
              </div>

              <label className="btn btn-secondary btn-full upload-btn">
                <Upload size={15} />
                <span>
                  {uploadingId === item.id ? 'Загрузка...' : 'Заменить иконку'}
                </span>
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp,image/gif"
                  onChange={(e) => handleUploadIcon(item.id, e)}
                  disabled={uploadingId !== null}
                  hidden
                />
              </label>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
