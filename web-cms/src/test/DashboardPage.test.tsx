import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { apiClient } from '../lib/apiClient';
import { DashboardPage } from '../pages/DashboardPage';

const MOCK_OVERVIEW = {
  days: 30,
  summary: {
    totalPois: 39,
    activePois: 38,
    totalCollections: 6,
    activeCollections: 6,
    totalUsers: 12,
    totalViews: 240,
    windowViews: 180,
    totalCheckIns: 60,
    geoVerifiedCheckIns: 55,
    overallConversionRate: 0.35,
    totalGeoAnomalies: 2,
  },
  dailyViews: [
    { date: '2026-12-15', views: 20, uniqueUsers: 8, checkIns: 5 },
    { date: '2026-12-16', views: 34, uniqueUsers: 12, checkIns: 9 },
  ],
  topPois: [
    {
      poiId: 'arch_1',
      title: 'Успенский Адмиралтейский храм',
      isActive: true,
      viewsCount: 50,
      uniqueViewersCount: 22,
      checkInsCount: 15,
      conversionRate: 0.3,
      averageRating: 4.9,
      ratingsCount: 8,
    },
  ],
  topCollections: [
    {
      collectionId: 'architecture',
      title: 'Архитектура',
      color: '#FF9898',
      totalPois: 12,
      viewsCount: 120,
      checkInsCount: 30,
      conversionRate: 0.25,
    },
  ],
  recentAnomalies: [],
};

describe('DashboardPage', () => {
  it('renders KPI cards, chart, top tables, and filters geo-anomalies', async () => {
    const user = userEvent.setup();

    vi.spyOn(apiClient, 'getAnalyticsOverview').mockResolvedValue(MOCK_OVERVIEW);
    const anomaliesSpy = vi
      .spyOn(apiClient, 'getAnomalies')
      .mockResolvedValueOnce({
        total: 2,
        items: [
          {
            id: 'anom-1',
            userId: 'u1',
            userLogin: 'demo_user1',
            userName: 'Путешественник',
            pointId: 'park_1',
            pointTitle: 'Кольцовский сквер',
            anomalyType: 'OUT_OF_RADIUS',
            distanceToPointMeters: 1450,
            distanceFromPreviousMeters: null,
            elapsedSeconds: null,
            speedMps: null,
            details: 'Вне радиуса',
            createdAt: '2026-12-16T12:15:00',
          },
        ],
      })
      .mockResolvedValueOnce({
        total: 1,
        items: [
          {
            id: 'anom-2',
            userId: 'u2',
            userLogin: 'speedy',
            userName: 'Гонщик',
            pointId: 'arch_1',
            pointTitle: 'Успенский храм',
            anomalyType: 'TELEPORT_SUSPECTED',
            distanceToPointMeters: 25,
            distanceFromPreviousMeters: 18000,
            elapsedSeconds: 30,
            speedMps: 600,
            details: 'Слишком высокая скорость',
            createdAt: '2026-12-16T13:00:00',
          },
        ],
      });

    render(
      <MemoryRouter>
        <DashboardPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('35.0%')).toBeInTheDocument();
    });

    expect(screen.getByText('Успенский Адмиралтейский храм')).toBeInTheDocument();
    expect(screen.getByText('Архитектура')).toBeInTheDocument();
    expect(screen.getByText('Кольцовский сквер')).toBeInTheDocument();
    expect(screen.getByRole('img', { name: /График просмотров/i })).toBeInTheDocument();

    const filterSelect = screen.getByLabelText('Фильтр типа геоаномалии');
    await user.selectOptions(filterSelect, 'TELEPORT_SUSPECTED');

    await waitFor(() => {
      expect(anomaliesSpy).toHaveBeenLastCalledWith({
        anomalyType: 'TELEPORT_SUSPECTED',
        limit: 15,
        offset: 0,
      });
      expect(screen.getByText('Гонщик')).toBeInTheDocument();
    });
  });
});
