import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { apiClient } from '../lib/apiClient';
import type { AuthSession, UserDto } from '../types/api';

interface AuthContextValue {
  session: AuthSession | null;
  user: UserDto | null;
  isAuthenticated: boolean;
  login: (login: string, password: string) => Promise<AuthSession>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [session, setSession] = useState<AuthSession | null>(() =>
    apiClient.syncSessionFromStorage()
  );

  useEffect(() => {
    return apiClient.subscribe((next) => {
      setSession(next);
    });
  }, []);

  const login = useCallback(async (loginInput: string, password: string) => {
    return apiClient.login(loginInput, password);
  }, []);

  const logout = useCallback(async () => {
    await apiClient.logout();
  }, []);

  return (
    <AuthContext.Provider
      value={{
        session,
        user: session?.user ?? null,
        isAuthenticated: Boolean(session && session.user.role === 'ADMIN'),
        login,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
