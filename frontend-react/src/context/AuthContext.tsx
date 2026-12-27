import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/services';
import { tokenStorage } from '../api/http';
import type { AuthResponse, Role, UserResponse } from '../types';

interface AuthContextValue {
  user: UserResponse | null;
  loading: boolean;
  setAuthSession: (auth: AuthResponse) => void;
  refreshProfile: () => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function homePathForRole(role?: Role): string {
  switch (role) {
    case 'DONOR':
      return '/donor';
    case 'BENEFICIARY':
      return '/beneficiary';
    case 'LOGISTICS':
      return '/logistics';
    case 'ADMIN':
      return '/admin';
    default:
      return '/';
  }
}

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<UserResponse | null>(() => {
    const raw = tokenStorage.getStoredUserJson();
    if (!raw) return null;
    try {
      return JSON.parse(raw) as UserResponse;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState<boolean>(() => Boolean(tokenStorage.getAccessToken()));

  const setAuthSession = useCallback((auth: AuthResponse) => {
    tokenStorage.setSession(auth);
    setUser(auth.user);
  }, []);

  const refreshProfile = useCallback(async () => {
    if (!tokenStorage.getAccessToken()) {
      setUser(null);
      return;
    }
    try {
      const fresh = await authApi.getProfile();
      tokenStorage.setStoredUser(fresh);
      setUser(fresh);
    } catch {
      // L'intercepteur gere l'expiration ; en cas d'echec reseau on garde le cache local
    }
  }, []);

  const logout = useCallback(async () => {
    const rt = tokenStorage.getRefreshToken();
    tokenStorage.clear();
    setUser(null);
    if (rt) {
      try {
        await authApi.logout(rt);
      } catch {
        // Deconnexion locale effective meme si le serveur est hors ligne
      }
    }
  }, []);

  useEffect(() => {
    let active = true;
    if (tokenStorage.getAccessToken()) {
      authApi
        .getProfile()
        .then((u) => {
          if (active) {
            tokenStorage.setStoredUser(u);
            setUser(u);
          }
        })
        .catch(() => {
          if (active && !tokenStorage.getAccessToken()) {
            setUser(null);
          }
        })
        .finally(() => {
          if (active) setLoading(false);
        });
    } else {
      setLoading(false);
    }

    const onForcedLogout = () => setUser(null);
    window.addEventListener('ms:logout', onForcedLogout);
    return () => {
      active = false;
      window.removeEventListener('ms:logout', onForcedLogout);
    };
  }, []);

  return (
    <AuthContext.Provider value={{ user, loading, setAuthSession, refreshProfile, logout }}>
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth doit être utilisé dans un AuthProvider');
  return ctx;
}
