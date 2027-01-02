import { API_GATEWAY_URL, downloadAuthenticatedFile, http, openAuthenticatedFile } from './http';
import type {
  AuditLogResponse,
  AuthResponse,
  CategoryResponse,
  CollectionResponse,
  CollectionStatus,
  DashboardResponse,
  DistributionResponse,
  ItemCondition,
  MaterialDonationResponse,
  MaterialDonationStatus,
  MediaFileResponse,
  MediaSummaryResponse,
  NeedResponse,
  NeedStatus,
  Page,
  PayPalDonationResponse,
  PayPalDonationStatus,
  PayPalOrderResponse,
  PriorityLevel,
  PublicImpactSummary,
  ReceiptVerificationResponse,
  Role,
  StructureResponse,
  StructureType,
  UserResponse,
  ValidationStatus,
} from '../types';

export const authApi = {
  register: async (payload: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    phone?: string;
    role: 'DONOR' | 'BENEFICIARY';
    structure?: {
      name: string;
      type: StructureType;
      region: string;
      province?: string;
      city: string;
      address?: string;
      latitude?: number | null;
      longitude?: number | null;
      description?: string;
      documentUrl?: string;
    };
  }) => (await http.post<AuthResponse>('/api/auth/register', payload)).data,

  login: async (email: string, password: string) =>
    (await http.post<AuthResponse>('/api/auth/login', { email, password })).data,

  logout: async (refreshToken: string) => {
    await http.post('/api/auth/logout', { refreshToken });
  },

  getProfile: async () => (await http.get<UserResponse>('/api/users/me')).data,

  updateProfile: async (payload: { firstName: string; lastName: string; phone?: string }) =>
    (await http.put<UserResponse>('/api/users/me', payload)).data,

  changePassword: async (payload: { currentPassword: string; newPassword: string }) =>
    (await http.put<AuthResponse>('/api/users/me/password', payload)).data,

  changeEmail: async (payload: { newEmail: string; currentPassword: string }) =>
    (await http.put<AuthResponse>('/api/users/me/email', payload)).data,

  updateMyStructure: async (payload: {
    name: string;
    type: StructureType;
    region: string;
    province?: string;
    city: string;
    address?: string;
    latitude?: number | null;
    longitude?: number | null;
    description?: string;
  }) => (await http.put<StructureResponse>('/api/users/me/structure', payload)).data,

  revalidateMyStructure: async () =>
    (await http.post<StructureResponse>('/api/users/me/structure/revalidate')).data,
};

export const structuresApi = {
  list: async (params: {
    q?: string;
    region?: string;
    type?: StructureType | '';
    page?: number;
    size?: number;
  } = {}) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<StructureResponse>>('/api/structures', { params: clean })).data;
  },

  getById: async (id: string) => (await http.get<StructureResponse>(`/api/structures/${id}`)).data,
};

export const mediaApi = {
  listForStructure: async (structureId: string) =>
    (await http.get<MediaFileResponse[]>(`/api/media/structures/${structureId}`)).data,

  summary: async (structureId: string) =>
    (await http.get<MediaSummaryResponse>(`/api/media/structures/${structureId}/summary`)).data,

  uploadImage: async (structureId: string, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return (
      await http.post<MediaFileResponse>(`/api/media/structures/${structureId}/images`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
    ).data;
  },

  uploadDocument: async (structureId: string, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return (
      await http.post<MediaFileResponse>(`/api/media/structures/${structureId}/documents`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
    ).data;
  },

  listForNeed: async (needId: string) =>
    (await http.get<MediaFileResponse[]>(`/api/media/needs/${needId}`)).data,

  uploadNeedImage: async (needId: string, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return (
      await http.post<MediaFileResponse>(`/api/media/needs/${needId}/images`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
    ).data;
  },

  listForDonation: async (donationId: string) =>
    (await http.get<MediaFileResponse[]>(`/api/media/donations/${donationId}`)).data,

  uploadDonationImage: async (donationId: string, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return (
      await http.post<MediaFileResponse>(`/api/media/donations/${donationId}/images`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
    ).data;
  },

  markPrimary: async (fileId: string) =>
    (await http.patch<MediaFileResponse>(`/api/media/files/${fileId}/primary`)).data,

  deleteFile: async (fileId: string) => {
    await http.delete(`/api/media/files/${fileId}`);
  },

  publicFileUrl: (fileId: string) => `${API_GATEWAY_URL}/api/media/files/${fileId}`,

  openPrivateDocument: (fileId: string, filename: string) =>
    openAuthenticatedFile(`/api/media/files/${fileId}`, filename),

  downloadPrivateDocument: (fileId: string, filename: string) =>
    downloadAuthenticatedFile(`/api/media/files/${fileId}`, filename),
};

export const needsApi = {
  listCategories: async () => (await http.get<CategoryResponse[]>('/api/categories')).data,

  listAllCategoriesAdmin: async () => (await http.get<CategoryResponse[]>('/api/categories/all')).data,

  listCategoriesPaged: async (page = 0, size = 5) =>
    (await http.get<Page<CategoryResponse>>('/api/categories/paged', { params: { page, size } })).data,

  createCategory: async (payload: { name: string; description?: string }) =>
    (await http.post<CategoryResponse>('/api/categories', payload)).data,

  updateCategory: async (id: string, payload: { name: string; description?: string }) =>
    (await http.put<CategoryResponse>(`/api/categories/${id}`, payload)).data,

  deleteCategory: async (id: string) => {
    await http.delete(`/api/categories/${id}`);
  },

  toggleCategory: async (id: string) =>
    (await http.patch<CategoryResponse>(`/api/categories/${id}/toggle`)).data,

  search: async (params: {
    structureId?: string;
    categoryId?: string;
    region?: string;
    status?: NeedStatus | '';
    priority?: PriorityLevel | '';
    acceptsFinancial?: boolean;
    q?: string;
    page?: number;
    size?: number;
  }) => {
    const clean = Object.fromEntries(
      Object.entries(params).filter(([, v]) => v !== undefined && v !== '')
    );
    return (await http.get<Page<NeedResponse>>('/api/needs', { params: clean })).data;
  },

  getById: async (id: string) => (await http.get<NeedResponse>(`/api/needs/${id}`)).data,

  create: async (payload: {
    title: string;
    description?: string;
    categoryId: string;
    requiredQuantity: number;
    acceptsFinancial: boolean;
    targetAmount?: number;
    region: string;
    province?: string;
    city: string;
    priority: PriorityLevel;
  }) => (await http.post<NeedResponse>('/api/needs', payload)).data,

  cancel: async (id: string) => (await http.patch<NeedResponse>(`/api/needs/${id}/cancel`)).data,
};

export const donationsApi = {
  proposeMaterial: async (payload: {
    needId?: string | null;
    categoryId?: string | null;
    description: string;
    condition: ItemCondition;
    proposedQuantity: number;
    pickupCity: string;
    notes?: string;
  }) => (await http.post<MaterialDonationResponse>('/api/donations/material', payload)).data,

  myMaterialDonations: async (page = 0, size = 5) =>
    (await http.get<Page<MaterialDonationResponse>>('/api/donations/material/my', { params: { page, size } })).data,

  getMaterialDonationById: async (id: string) =>
    (await http.get<MaterialDonationResponse>(`/api/donations/material/${id}`)).data,

  listMaterialDonations: async (params: { status?: MaterialDonationStatus | ''; page?: number; size?: number }) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<MaterialDonationResponse>>('/api/donations/material', { params: clean })).data;
  },

  acceptMaterial: async (id: string, acceptedQuantity: number) =>
    (await http.patch<MaterialDonationResponse>(`/api/donations/material/${id}/accept`, { acceptedQuantity })).data,

  rejectMaterial: async (id: string) =>
    (await http.patch<MaterialDonationResponse>(`/api/donations/material/${id}/reject`)).data,

  createPayPalOrder: async (payload: {
    needId?: string | null;
    amount: number;
    currency: 'EUR' | 'USD';
    notes?: string;
  }) => (await http.post<PayPalOrderResponse>('/api/donations/paypal/orders', payload)).data,

  capturePayPalOrder: async (orderId: string) =>
    (await http.post<PayPalDonationResponse>(`/api/donations/paypal/orders/${orderId}/capture`)).data,

  myPayPalDonations: async (page = 0, size = 5) =>
    (await http.get<Page<PayPalDonationResponse>>('/api/donations/paypal/my', { params: { page, size } })).data,

  listPayPalDonations: async (
    params: { q?: string; status?: PayPalDonationStatus | ''; page?: number; size?: number } = {}
  ) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<PayPalDonationResponse>>('/api/donations/paypal', { params: clean })).data;
  },

  downloadReceiptPdf: (receiptId: string, receiptNumber?: string | null) =>
    downloadAuthenticatedFile(`/api/donations/receipts/${receiptId}/pdf`, `${receiptNumber || 'recu'}.pdf`),

  verifyReceipt: async (receiptNumber: string) =>
    (await http.get<ReceiptVerificationResponse>(`/api/donations/receipts/verify/${encodeURIComponent(receiptNumber)}`)).data,
};

export const logisticsApi = {
  listCollections: async (params: { status?: CollectionStatus | ''; page?: number; size?: number }) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<CollectionResponse>>('/api/logistics/collections', { params: clean })).data;
  },

  planCollection: async (payload: {
    title: string;
    scheduledDate: string;
    pickupZone: string;
    donationIds: string[];
  }) => (await http.post<CollectionResponse>('/api/logistics/collections', payload)).data,

  startCollection: async (id: string) =>
    (await http.patch<CollectionResponse>(`/api/logistics/collections/${id}/start`)).data,

  completeCollection: async (id: string) =>
    (await http.patch<CollectionResponse>(`/api/logistics/collections/${id}/complete`)).data,

  cancelCollection: async (id: string) =>
    (await http.patch<CollectionResponse>(`/api/logistics/collections/${id}/cancel`)).data,

  listDistributions: async (params: { structureId?: string; page?: number; size?: number }) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<DistributionResponse>>('/api/logistics/distributions', { params: clean })).data;
  },

  createDistribution: async (payload: {
    donationId: string;
    needId?: string | null;
    beneficiaryStructureId: string;
    allocatedQuantity: number;
    sourceType: 'MATERIAL_DONATION' | 'PAYPAL_FUNDS';
  }) => (await http.post<DistributionResponse>('/api/logistics/distributions', payload)).data,

  confirmReception: async (distributionId: string, payload: { receivedQuantity: number; comment?: string }) =>
    (await http.post<DistributionResponse>(`/api/logistics/distributions/${distributionId}/confirm`, payload)).data,

  reportDeliveryIssue: async (distributionId: string, payload: { issueType: string; comment: string }) =>
    (await http.post<DistributionResponse>(`/api/logistics/distributions/${distributionId}/report-issue`, payload)).data,

  resolveDeliveryIssue: async (distributionId: string, resolutionNote?: string) =>
    (
      await http.patch<DistributionResponse>(`/api/logistics/distributions/${distributionId}/resolve-issue`, {
        resolutionNote: resolutionNote || undefined,
      })
    ).data,
};

export const analyticsApi = {
  publicSummary: async () => (await http.get<PublicImpactSummary>('/api/analytics/public/summary')).data,

  dashboard: async () => (await http.get<DashboardResponse>('/api/analytics/dashboard')).data,

  auditLogs: async (params: { entityType?: string; page?: number; size?: number }) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<AuditLogResponse>>('/api/audit/logs', { params: clean })).data;
  },

  exportAuditCsv: () => downloadAuthenticatedFile('/api/analytics/export/audit.csv', 'madrassa-audit-logs.csv'),

  exportMetricsCsv: () =>
    downloadAuthenticatedFile('/api/analytics/export/metrics.csv', 'madrassa-daily-metrics.csv'),
};

export const adminApi = {
  listStructures: async (params: { status?: ValidationStatus | ''; page?: number; size?: number }) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<StructureResponse>>('/api/admin/structures', { params: clean })).data;
  },

  updateStructureStatus: async (id: string, status: 'APPROVED' | 'REJECTED', reason?: string) =>
    (await http.patch<StructureResponse>(`/api/admin/structures/${id}/status`, { status, reason })).data,

  listUsers: async (params: { q?: string; role?: Role | ''; page?: number; size?: number } = {}) => {
    const clean = Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== ''));
    return (await http.get<Page<UserResponse>>('/api/admin/users', { params: clean })).data;
  },

  createUser: async (payload: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    phone?: string;
    role: Role;
    structure?: {
      name: string;
      type: StructureType;
      region: string;
      province?: string;
      city: string;
      address?: string;
      description?: string;
    };
  }) => (await http.post<UserResponse>('/api/admin/users', payload)).data,

  updateUser: async (
    id: string,
    payload: { firstName: string; lastName: string; email: string; phone?: string; role: Role }
  ) => (await http.put<UserResponse>(`/api/admin/users/${id}`, payload)).data,

  updateUserEnabled: async (id: string, enabled: boolean) =>
    (await http.patch<UserResponse>(`/api/admin/users/${id}/enabled`, { enabled })).data,

  resetUserPassword: async (id: string, newPassword: string) => {
    await http.post(`/api/admin/users/${id}/reset-password`, { newPassword });
  },

  deleteUser: async (id: string) => {
    await http.delete(`/api/admin/users/${id}`);
  },
};
