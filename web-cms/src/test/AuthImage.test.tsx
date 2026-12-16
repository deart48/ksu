import { render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthImage } from '../components/AuthImage';
import { apiClient } from '../lib/apiClient';

describe('AuthImage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('renders placeholder when src is empty', () => {
    render(<AuthImage src={null} alt="Пусто" placeholderText="Нет обложки" />);
    expect(screen.getByText('Нет обложки')).toBeInTheDocument();
  });

  it('fetches protected media with Bearer token and revokes Blob URL on unmount', async () => {
    const blob = new Blob(['fake-image'], { type: 'image/png' });
    const spyFetch = vi
      .spyOn(apiClient, 'fetchProtectedBlob')
      .mockResolvedValue(blob);

    const createObjectUrlMock = vi.fn(() => 'blob:http://localhost/mock-img-1');
    const revokeObjectUrlMock = vi.fn();
    vi.stubGlobal('URL', {
      ...URL,
      createObjectURL: createObjectUrlMock,
      revokeObjectURL: revokeObjectUrlMock,
    });

    const { unmount } = render(
      <AuthImage src="/uploads/points/arch_1.png" alt="Храм" />
    );

    await waitFor(() => {
      const img = screen.getByRole('img', { name: 'Храм' });
      expect(img).toHaveAttribute('src', 'blob:http://localhost/mock-img-1');
    });

    expect(spyFetch).toHaveBeenCalledWith('/uploads/points/arch_1.png');
    expect(createObjectUrlMock).toHaveBeenCalledWith(blob);

    unmount();
    expect(revokeObjectUrlMock).toHaveBeenCalledWith('blob:http://localhost/mock-img-1');
  });
});
