'use client';

import {
  createContext,
  useCallback,
  useContext,
  useState,
  type ReactNode,
} from 'react';

export type AuthUser = {
  email: string;
  name: string;
};

/**
 * authenticated: signed in (auth_token is set).
 * signup_required: the Google account is not registered yet (signup_token is set).
 * not_allowed: the Google account is not on the signup allowlist.
 */
export type LoginResult = 'authenticated' | 'signup_required' | 'not_allowed';

type AuthContextValue = {
  user: AuthUser | null;
  isLoading: boolean;
  login: (idToken: string) => Promise<LoginResult>;
  signOut: () => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [isLoading, setIsLoading] = useState(false);

  const login = useCallback(async (idToken: string): Promise<LoginResult> => {
    setIsLoading(true);
    try {
      const res = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ idToken }),
      });
      if (res.status === 403) return 'not_allowed';
      if (!res.ok) throw new Error(`Login failed: ${res.status}`);
      const data: {
        status: 'authenticated' | 'signup_required';
        email: string;
        name: string;
      } = await res.json();
      setUser({ email: data.email, name: data.name });
      return data.status;
    } finally {
      setIsLoading(false);
    }
  }, []);

  const signOut = useCallback(async () => {
    await fetch('/api/auth/logout', { method: 'POST', credentials: 'include' });
    setUser(null);
  }, []);

  return (
    <AuthContext.Provider value={{ user, isLoading, login, signOut }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
