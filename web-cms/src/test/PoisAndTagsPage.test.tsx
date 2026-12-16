import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { apiClient } from '../lib/apiClient';
import { PoisPage } from '../pages/PoisPage';
import { TagsPage } from '../pages/TagsPage';

describe('PoisPage and TagsPage', () => {
  it('filters POIs by tagId and performs soft delete', async () => {
    const user = userEvent.setup();

    vi.spyOn(apiClient, 'fetchProtectedBlob').mockResolvedValue(
      new Blob(['img'], { type: 'image/png' })
    );
    vi.stubGlobal('URL', {
      ...URL,
      createObjectURL: vi.fn(() => 'blob:mock'),
      revokeObjectURL: vi.fn(),
    });

    vi.spyOn(apiClient, 'listTags').mockResolvedValue([
      { id: 'architecture', name: 'Архитектура', slug: 'architecture', category: 'theme', poiCount: 1 },
    ]);
    vi.spyOn(apiClient, 'listCollections').mockResolvedValue([]);

    const listPoisSpy = vi.spyOn(apiClient, 'listPois').mockResolvedValue({
      total: 1,
      items: [
        {
          id: 'arch_1',
          title: 'Успенский храм',
          description: 'Описание',
          shortDescription: 'Старейший храм',
          latitude: 51.6686,
          longitude: 39.2115,
          address: 'ул. Софьи Перовской, 9',
          imageUrl: 'points/uspenskiy.jpg',
          imageFullUrl: null,
          audioUrl: null,
          visitDurationMin: 30,
          pointsReward: 20,
          isActive: true,
          tagIds: ['architecture'],
          collections: [],
          viewsCount: 10,
          checkInsCount: 4,
          averageRating: 4.8,
          ratingsCount: 2,
          createdAt: '2026-01-01T00:00:00',
          updatedAt: '2026-01-01T00:00:00',
        },
      ],
    });
    const deletePoiSpy = vi
      .spyOn(apiClient, 'deletePoi')
      .mockResolvedValue({ id: 'arch_1', deleted: true, soft: true });

    render(
      <MemoryRouter>
        <PoisPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Успенский храм')).toBeInTheDocument();
    });

    await user.selectOptions(screen.getByLabelText('Фильтр по тегу'), 'architecture');
    await waitFor(() => {
      expect(listPoisSpy).toHaveBeenLastCalledWith(
        expect.objectContaining({ tagId: 'architecture', offset: 0 })
      );
    });

    await user.click(screen.getByTitle('Скрыть (soft delete)'));
    await user.click(screen.getByRole('button', { name: 'Скрыть' }));

    await waitFor(() => {
      expect(deletePoiSpy).toHaveBeenCalledWith('arch_1', true);
    });
  });

  it('creates a new tag on TagsPage', async () => {
    const user = userEvent.setup();
    vi.spyOn(apiClient, 'listTags')
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([
        { id: 'history', name: 'История', slug: 'history', category: 'theme', poiCount: 0 },
      ]);
    const createTagSpy = vi.spyOn(apiClient, 'createTag').mockResolvedValue({
      id: 'history',
      name: 'История',
      slug: 'history',
      category: 'theme',
      poiCount: 0,
    });

    render(
      <MemoryRouter>
        <TagsPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Теги не найдены')).toBeInTheDocument();
    });

    await user.type(screen.getByPlaceholderText(/Название/i), 'История');
    await user.click(screen.getByRole('button', { name: /Добавить/i }));

    await waitFor(() => {
      expect(createTagSpy).toHaveBeenCalledWith({
        id: null,
        name: 'История',
        slug: null,
        category: null,
      });
      expect(screen.getByText('История')).toBeInTheDocument();
    });
  });
});
