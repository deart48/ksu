import React, { useEffect, useState } from 'react';
import { ImageOff } from 'lucide-react';
import { apiClient } from '../lib/apiClient';

interface AuthImageProps {
  src?: string | null;
  alt: string;
  className?: string;
  placeholderText?: string;
}

export const AuthImage: React.FC<AuthImageProps> = ({
  src,
  alt,
  className = '',
  placeholderText = 'Нет фото',
}) => {
  const [objectUrl, setObjectUrl] = useState<string | null>(null);
  const [status, setStatus] = useState<'idle' | 'loading' | 'ready' | 'error'>(
    src ? 'loading' : 'idle'
  );

  useEffect(() => {
    if (!src || !src.trim()) {
      setObjectUrl(null);
      setStatus('idle');
      return;
    }

    let cancelled = false;
    let createdUrl: string | null = null;
    setStatus('loading');

    apiClient
      .fetchProtectedBlob(src)
      .then((blob) => {
        if (cancelled) return;
        createdUrl = URL.createObjectURL(blob);
        setObjectUrl(createdUrl);
        setStatus('ready');
      })
      .catch(() => {
        if (cancelled) return;
        setObjectUrl(null);
        setStatus('error');
      });

    return () => {
      cancelled = true;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [src]);

  if (!src || !src.trim()) {
    return (
      <div className={`auth-image-placeholder ${className}`} aria-label={alt}>
        <ImageOff size={18} />
        <span>{placeholderText}</span>
      </div>
    );
  }

  if (status === 'loading') {
    return (
      <div className={`auth-image-placeholder auth-image-loading ${className}`} aria-label={alt}>
        <span>Загрузка...</span>
      </div>
    );
  }

  if (status === 'error' || !objectUrl) {
    return (
      <div className={`auth-image-placeholder auth-image-error ${className}`} aria-label={alt}>
        <ImageOff size={18} />
        <span>Ошибка фото</span>
      </div>
    );
  }

  return <img src={objectUrl} alt={alt} className={className} />;
};
