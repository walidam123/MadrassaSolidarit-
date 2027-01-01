import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import type { AuthResponse } from '../types';

/**
 * Client HTTP unique connecte EXCLUSIVEMENT a api-gateway (port 8080).
 */
export const API_GATEWAY_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const ACCESS_TOKEN_KEY = 'ms_access_token';
const REFRESH_TOKEN_KEY = 'ms_refresh_token';
const USER_KEY = 'ms_user';

export const tokenStorage = {
  getAccessToken: () => localStorage.getItem(ACCESS_TOKEN_KEY),
  getRefreshToken: () => localStorage.getItem(REFRESH_TOKEN_KEY),
  getStoredUserJson: () => localStorage.getItem(USER_KEY),
  setSession: (auth: AuthResponse) => {
    localStorage.setItem(ACCESS_TOKEN_KEY, auth.accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, auth.refreshToken);
    localStorage.setItem(USER_KEY, JSON.stringify(auth.user));
  },
  setStoredUser: (user: unknown) => {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },
  clear: () => {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
};

// Suivi global des requetes en cours (barre de progression en haut d'ecran)
let activeRequests = 0;
const activityListeners = new Set<(count: number) => void>();

function notifyActivity() {
  activityListeners.forEach((cb) => cb(activeRequests));
}

export function subscribeHttpActivity(cb: (count: number) => void): () => void {
  activityListeners.add(cb);
  cb(activeRequests);
  return () => {
    activityListeners.delete(cb);
  };
}

export const http = axios.create({
  baseURL: API_GATEWAY_URL,
  headers: { 'Content-Type': 'application/json' },
  timeout: 20000,
});

http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  activeRequests += 1;
  notifyActivity();
  const token = tokenStorage.getAccessToken();
  if (token && config.headers) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let refreshPromise: Promise<string | null> | null = null;

http.interceptors.response.use(
  (res) => {
    activeRequests = Math.max(0, activeRequests - 1);
    notifyActivity();
    return res;
  },
  async (error: AxiosError) => {
    activeRequests = Math.max(0, activeRequests - 1);
    notifyActivity();

    const original = error.config as (InternalAxiosRequestConfig & { _retry?: boolean }) | undefined;
    const isAuthRoute = original?.url?.startsWith('/api/auth/');

    if (error.response?.status === 401 && original && !original._retry && !isAuthRoute) {
      const refreshToken = tokenStorage.getRefreshToken();
      if (refreshToken) {
        original._retry = true;
        if (!refreshPromise) {
          refreshPromise = axios
            .post<AuthResponse>(`${API_GATEWAY_URL}/api/auth/refresh`, { refreshToken })
            .then((r) => {
              tokenStorage.setSession(r.data);
              return r.data.accessToken;
            })
            .catch(() => {
              tokenStorage.clear();
              window.dispatchEvent(new Event('ms:logout'));
              return null;
            })
            .finally(() => {
              refreshPromise = null;
            });
        }
        const newToken = await refreshPromise;
        if (newToken && original.headers) {
          original.headers.Authorization = `Bearer ${newToken}`;
          return http(original);
        }
      }
    }
    return Promise.reject(error);
  }
);

const TECHNICAL_PATTERNS =
  /(exception|stack|sql|jdbc|feign|loadbalancer|eureka|kafka|circuit|gateway|connection refused|econnrefused|timeout of|status code \d+|internal server error|bad gateway|service unavailable|localhost:\d+)/i;

/** Retourne toujours un message clair et comprhensible pour l'utilisateur, sans jargon technique. */
export function extractErrorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    if (!err.response) {
      return 'Connexion momentanément impossible. Vérifiez votre accès réseau puis réessayez.';
    }
    const status = err.response.status;
    if (status === 401) {
      return 'Votre session a expiré ou vos identifiants sont incorrects.';
    }
    if (status === 403) {
      const data = err.response.data as { detail?: string } | undefined;
      if (data?.detail && !TECHNICAL_PATTERNS.test(data.detail)) {
        return data.detail;
      }
      return 'Vous n’avez pas les droits nécessaires pour effectuer cette action.';
    }
    if (status === 413) {
      return 'Le fichier sélectionné est trop volumineux (max 5 Mo par image, 10 Mo par PDF).';
    }
    if (status === 502 || status === 503 || status === 504) {
      return 'Le service est momentanément indisponible. Veuillez réessayer dans quelques instants.';
    }
    if (status >= 500) {
      return 'Une erreur inattendue est survenue. Veuillez réessayer dans quelques instants.';
    }

    const data = err.response.data as
      | { detail?: string; message?: string; errors?: Record<string, string> }
      | undefined;
    if (data?.errors && Object.keys(data.errors).length > 0) {
      const details = Object.entries(data.errors)
        .map(([k, v]) => `${k} : ${v}`)
        .join(' • ');
      return `${data.detail || 'Veuillez vérifier les informations saisies.'} (${details})`;
    }
    if (data?.detail && !TECHNICAL_PATTERNS.test(data.detail)) {
      return data.detail;
    }
    if (data?.message && !TECHNICAL_PATTERNS.test(data.message)) {
      return data.message;
    }
    return 'Impossible de traiter votre demande. Veuillez vérifier les informations saisies.';
  }
  if (err instanceof Error && err.message && !TECHNICAL_PATTERNS.test(err.message)) {
    return err.message;
  }
  return 'Une erreur inattendue est survenue. Veuillez réessayer.';
}

/** Telecharge un fichier binaire (PDF / CSV) via l'API Gateway en conservant le JWT. */
export async function downloadAuthenticatedFile(path: string, fallbackFilename: string): Promise<void> {
  const res = await http.get<Blob>(path, { responseType: 'blob' });
  const disposition = res.headers['content-disposition'] as string | undefined;
  let filename = fallbackFilename;
  const match = disposition?.match(/filename="?([^"]+)"?/i);
  if (match?.[1]) {
    filename = match[1];
  }
  const url = window.URL.createObjectURL(res.data);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(url);
}

/** Ouvre un document prive (ex: PDF GridFS) dans un nouvel onglet en envoyant le JWT via Axios. */
export async function openAuthenticatedFile(path: string, fallbackFilename: string): Promise<void> {
  const res = await http.get<Blob>(path, { responseType: 'blob' });
  const contentType = (res.headers['content-type'] as string | undefined) || 'application/pdf';
  const blob = new Blob([res.data], { type: contentType });
  const url = window.URL.createObjectURL(blob);
  const opened = window.open(url, '_blank', 'noopener,noreferrer');
  if (!opened) {
    const link = document.createElement('a');
    link.href = url;
    link.download = fallbackFilename;
    document.body.appendChild(link);
    link.click();
    link.remove();
  }
  window.setTimeout(() => window.URL.revokeObjectURL(url), 60_000);
}
