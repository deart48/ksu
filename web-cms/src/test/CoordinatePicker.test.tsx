import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { CoordinatePicker } from '../components/CoordinatePicker';

describe('CoordinatePicker', () => {
  it('renders fallback interactive map when VITE_YANDEX_MAPS_API_KEY is unset and updates coordinates on click', () => {
    const onChange = vi.fn();
    render(
      <CoordinatePicker latitude={51.6686} longitude={39.2115} onChange={onChange} />
    );

    const svgMap = screen.getByTestId('fallback-coord-map');
    expect(svgMap).toBeInTheDocument();

    vi.spyOn(svgMap, 'getBoundingClientRect').mockReturnValue({
      x: 0,
      y: 0,
      left: 0,
      top: 0,
      width: 600,
      height: 320,
      right: 600,
      bottom: 320,
      toJSON: () => ({}),
    });

    fireEvent.click(svgMap, { clientX: 300, clientY: 160 });

    expect(onChange).toHaveBeenCalledTimes(1);
    const [nextLat, nextLng] = onChange.mock.calls[0];
    expect(nextLat).toBeCloseTo(51.67, 2);
    expect(nextLng).toBeCloseTo(39.21, 2);
  });

  it('updates coordinates from numeric inputs and preset buttons', () => {
    const onChange = vi.fn();
    render(
      <CoordinatePicker latitude={51.6686} longitude={39.2115} onChange={onChange} />
    );

    const latInput = screen.getByLabelText(/Широта/i);
    fireEvent.change(latInput, { target: { value: '51.675' } });
    expect(onChange).toHaveBeenCalledWith(51.675, 39.2115);

    fireEvent.click(screen.getByRole('button', { name: 'Кольцовский сквер' }));
    expect(onChange).toHaveBeenCalledWith(51.6615, 39.2005);
  });
});
