import React from 'react';
import type { DailyViewStatDto } from '../types/api';

interface DailyViewsChartProps {
  data: DailyViewStatDto[];
}

export const DailyViewsChart: React.FC<DailyViewsChartProps> = ({ data }) => {
  if (data.length === 0) {
    return (
      <div className="empty-state-box">
        За выбранный период данных по просмотрам <code>poi_views</code> пока нет.
      </div>
    );
  }

  const maxVal = Math.max(
    1,
    ...data.map((d) => Math.max(d.views, d.checkIns, d.uniqueUsers))
  );

  const width = 760;
  const height = 240;
  const padLeft = 40;
  const padRight = 16;
  const padTop = 18;
  const padBottom = 38;
  const plotWidth = width - padLeft - padRight;
  const plotHeight = height - padTop - padBottom;
  const groupWidth = plotWidth / data.length;
  const barWidth = Math.max(4, Math.min(18, groupWidth * 0.36));

  const tickStep = Math.max(1, Math.ceil(data.length / 7));

  return (
    <div className="chart-container">
      <div className="chart-legend">
        <span className="legend-item">
          <span className="legend-dot legend-views" /> Просмотры (poi_views)
        </span>
        <span className="legend-item">
          <span className="legend-dot legend-checkins" /> Чекины
        </span>
      </div>

      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="daily-chart-svg"
        role="img"
        aria-label="График просмотров и чекинов по дням"
      >
        {[0, 0.25, 0.5, 0.75, 1].map((fraction) => {
          const y = padTop + plotHeight * (1 - fraction);
          const tickVal = Math.round(maxVal * fraction);
          return (
            <g key={fraction}>
              <line
                x1={padLeft}
                y1={y}
                x2={width - padRight}
                y2={y}
                stroke="#e2e8f0"
                strokeDasharray="3 3"
              />
              <text
                x={padLeft - 6}
                y={y + 4}
                textAnchor="end"
                fontSize="10"
                fill="#64748b"
              >
                {tickVal}
              </text>
            </g>
          );
        })}

        {data.map((item, idx) => {
          const centerX = padLeft + idx * groupWidth + groupWidth / 2;
          const viewsHeight = (item.views / maxVal) * plotHeight;
          const checkInsHeight = (item.checkIns / maxVal) * plotHeight;
          const showLabel = idx % tickStep === 0 || idx === data.length - 1;

          return (
            <g key={item.date}>
              <rect
                x={centerX - barWidth - 1}
                y={padTop + plotHeight - viewsHeight}
                width={barWidth}
                height={Math.max(1, viewsHeight)}
                rx="2"
                fill="#2563eb"
              >
                <title>
                  {`${item.date}: просмотров ${item.views}, уникальных ${item.uniqueUsers}`}
                </title>
              </rect>
              <rect
                x={centerX + 1}
                y={padTop + plotHeight - checkInsHeight}
                width={barWidth}
                height={Math.max(1, checkInsHeight)}
                rx="2"
                fill="#10b981"
              >
                <title>{`${item.date}: чекинов ${item.checkIns}`}</title>
              </rect>
              {showLabel && (
                <text
                  x={centerX}
                  y={height - 14}
                  textAnchor="middle"
                  fontSize="10"
                  fill="#64748b"
                >
                  {item.date.slice(5)}
                </text>
              )}
            </g>
          );
        })}
      </svg>
    </div>
  );
};
