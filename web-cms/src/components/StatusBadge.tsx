import React from 'react';

interface StatusBadgeProps {
  active: boolean;
  activeText?: string;
  inactiveText?: string;
}

export const StatusBadge: React.FC<StatusBadgeProps> = ({
  active,
  activeText = 'Активна',
  inactiveText = 'Скрыта',
}) => {
  return (
    <span className={`badge ${active ? 'badge-success' : 'badge-muted'}`}>
      {active ? activeText : inactiveText}
    </span>
  );
};
