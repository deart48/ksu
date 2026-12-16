import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { apiClient } from '../lib/apiClient';
import { CollectionEditorPage } from '../pages/CollectionEditorPage';

describe('CollectionEditorPage', () => {
  it('adds and reorders POIs and persists via PUT /collections/:id/pois', async () => {
    const user = userEvent.setup();

    vi.spyOn(apiClient, 'fetchProtectedBlob').mockResolvedValue(
      new Blob(['img'], { type: 'image/png' })
    );
    vi.stubGlobal('URL', {
      ...URL,
      createObjectURL: vi.fn(() => 'blob:mock'),
      revokeObjectURL: vi.fn(),
    });

    vi.spyOn(apiClient, 'listPois').mockResolvedValue({
      total: 3,
      items: [
        {
          id: 'arch_1',
          title: 'Храм',
          description: 'Desc',
          shortDescription: null,
          latitude: 51.66,
          longitude: 39.21,
          address: null,
          imageUrl: null,
          imageFullUrl: null,
          audioUrl: null,
          visitDurationMin: 30,
          pointsReward: 20,
          isActive: true,
          tagIds: [],
          collections: [],
          viewsCount: 0,
          checkInsCount: 0,
          averageRating: null,
          ratingsCount: 0,
          createdAt: '2026-01-01T00:00:00',
          updatedAt: '2026-01-01T00:00:00',
        },
        {
          id: 'arch_2',
          title: 'Театр',
          description: 'Desc 2',
          shortDescription: null,
          latitude: 51.67,
          longitude: 39.2,
          address: null,
          imageUrl: null,
          imageFullUrl: null,
          audioUrl: null,
          visitDurationMin: 25,
          pointsReward: 15,
          isActive: true,
          tagIds: [],
          collections: [],
          viewsCount: 0,
          checkInsCount: 0,
          averageRating: null,
          ratingsCount: 0,
          createdAt: '2026-01-01T00:00:00',
          updatedAt: '2026-01-01T00:00:00',
        },
      ],
    });

    vi.spyOn(apiClient, 'getCollection').mockResolvedValue({
      collection: {
        id: 'architecture',
        title: 'Архитектура',
        description: 'Маршрут',
        imageUrl: null,
        imageFullUrl: null,
        iconUrl: null,
        iconFullUrl: null,
        color: '#FF9898',
        difficulty: 'medium',
        estimatedTimeMinutes: 120,
        orderIndex: 1,
        isQuest: true,
        isActive: true,
        totalPois: 1,
        activePois: 1,
        createdAt: '2026-01-01T00:00:00',
      },
      pois: [
        {
          poiId: 'arch_1',
          title: 'Храм',
          shortDescription: null,
          latitude: 51.66,
          longitude: 39.21,
          imageUrl: null,
          imageFullUrl: null,
          visitDurationMin: 30,
          pointsReward: 20,
          isActive: true,
          orderIndex: 0,
        },
      ],
    });

    const replaceSpy = vi
      .spyOn(apiClient, 'replaceCollectionPois')
      .mockResolvedValue({
        collection: {
          id: 'architecture',
          title: 'Архитектура',
          description: 'Маршрут',
          imageUrl: null,
          imageFullUrl: null,
          iconUrl: null,
          iconFullUrl: null,
          color: '#FF9898',
          difficulty: 'medium',
          estimatedTimeMinutes: 120,
          orderIndex: 1,
          isQuest: true,
          isActive: true,
          totalPois: 2,
          activePois: 2,
          createdAt: '2026-01-01T00:00:00',
        },
        pois: [
          {
            poiId: 'arch_2',
            title: 'Театр',
            shortDescription: null,
            latitude: 51.67,
            longitude: 39.2,
            imageUrl: null,
            imageFullUrl: null,
            visitDurationMin: 25,
            pointsReward: 15,
            isActive: true,
            orderIndex: 0,
          },
          {
            poiId: 'arch_1',
            title: 'Храм',
            shortDescription: null,
            latitude: 51.66,
            longitude: 39.21,
            imageUrl: null,
            imageFullUrl: null,
            visitDurationMin: 30,
            pointsReward: 20,
            isActive: true,
            orderIndex: 1,
          },
        ],
      });

    render(
      <MemoryRouter initialEntries={['/collections/architecture']}>
        <Routes>
          <Route path="/collections/:id" element={<CollectionEditorPage />} />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Подборка: Архитектура')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Добавить/i }));
    await user.click(screen.getByRole('button', { name: 'Поднять Театр выше' }));
    await user.click(screen.getByRole('button', { name: /Сохранить порядок/i }));

    await waitFor(() => {
      expect(replaceSpy).toHaveBeenCalledWith('architecture', {
        items: [
          { poiId: 'arch_2', orderIndex: 0 },
          { poiId: 'arch_1', orderIndex: 1 },
        ],
      });
    });
  });
});
