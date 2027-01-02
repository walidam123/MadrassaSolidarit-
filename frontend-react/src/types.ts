export type Role = 'DONOR' | 'BENEFICIARY' | 'LOGISTICS' | 'ADMIN';
export type StructureType = 'SCHOOL' | 'ASSOCIATION';
export type ValidationStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type PriorityLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type NeedStatus = 'OPEN' | 'PARTIALLY_COVERED' | 'SATISFIED' | 'CLOSED' | 'CANCELLED';
export type ItemCondition = 'NEW' | 'GOOD_CONDITION';
export type MaterialDonationStatus =
  | 'PROPOSED'
  | 'ACCEPTED'
  | 'REJECTED'
  | 'IN_COLLECTION'
  | 'COLLECTED'
  | 'DISTRIBUTED';
export type PayPalDonationStatus = 'INITIATED' | 'PENDING' | 'COMPLETED' | 'FAILED' | 'CANCELLED' | 'REFUNDED';
export type CollectionStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';

export const MOROCCAN_REGIONS = [
  'Tanger-Tétouan-Al Hoceïma',
  'L’Oriental',
  'Fès-Meknès',
  'Rabat-Salé-Kénitra',
  'Béni Mellal-Khénifra',
  'Casablanca-Settat',
  'Marrakech-Safi',
  'Drâa-Tafilalet',
  'Souss-Massa',
  'Guelmim-Oued Noun',
  'Laâyoune-Sakia El Hamra',
  'Dakhla-Oued Ed-Dahab',
] as const;

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface StructureResponse {
  id: string;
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
  validationStatus: ValidationStatus;
  rejectionReason?: string;
}

export interface UserResponse {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  role: Role;
  enabled: boolean;
  structure?: StructureResponse | null;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserResponse;
}

export interface CategoryResponse {
  id: string;
  name: string;
  description?: string;
  active: boolean;
}

export interface NeedResponse {
  id: string;
  beneficiaryStructureId: string;
  beneficiaryStructureName?: string | null;
  categoryId: string;
  categoryName: string;
  title: string;
  description?: string;
  requiredQuantity: number;
  coveredQuantity: number;
  remainingQuantity: number;
  acceptsFinancial: boolean;
  targetAmount?: number | null;
  collectedAmount: number;
  remainingAmount?: number | null;
  region: string;
  province?: string;
  city: string;
  priority: PriorityLevel;
  status: NeedStatus;
  createdAt?: string;
}

export interface MaterialDonationResponse {
  id: string;
  donorId: string;
  needId?: string | null;
  categoryId: string;
  description: string;
  condition: ItemCondition;
  proposedQuantity: number;
  acceptedQuantity?: number | null;
  allocatedQuantity: number;
  remainingQuantity: number;
  deliveredQuantity: number;
  pickupCity: string;
  notes?: string | null;
  status: MaterialDonationStatus;
  createdAt?: string;
}

export interface PayPalOrderResponse {
  donationId: string;
  orderId: string;
  status: PayPalDonationStatus;
  amount: number;
  currency: string;
  equivalentMad: number;
}

export interface PayPalDonationResponse {
  id: string;
  orderId: string;
  captureId?: string | null;
  status: PayPalDonationStatus;
  amount: number;
  currency: string;
  equivalentMad?: number | null;
  paidAt?: string | null;
  createdAt?: string | null;
  donorId?: string | null;
  donorName?: string | null;
  donorEmail?: string | null;
  needId?: string | null;
  needTitle?: string | null;
  beneficiaryName?: string | null;
  notes?: string | null;
  receiptId?: string | null;
  receiptNumber?: string | null;
  receiptUrl?: string | null;
}

export interface CollectionResponse {
  id: string;
  title: string;
  scheduledDate: string;
  pickupZone: string;
  coordinatorId: string;
  status: CollectionStatus;
  donationIds: string[];
  createdAt?: string;
}

export interface ReceptionConfirmationDto {
  id: string;
  receivedQuantity: number;
  receivedAt: string;
  comment?: string;
  confirmedByUserId: string;
}

export type DeliveryIssueType =
  | 'NOT_RECEIVED'
  | 'WRONG_QUANTITY'
  | 'DAMAGED_ITEMS'
  | 'WRONG_ITEMS'
  | 'OTHER';

export const DELIVERY_ISSUE_LABELS: Record<string, string> = {
  NOT_RECEIVED: 'Don non reçu',
  WRONG_QUANTITY: 'Quantité incorrecte ou manquante',
  DAMAGED_ITEMS: 'Matériel endommagé',
  WRONG_ITEMS: 'Matériel non conforme à l’affectation',
  OTHER: 'Autre anomalie',
};

export interface DeliveryIssueDto {
  type: DeliveryIssueType | string;
  comment: string;
  reportedAt: string;
  reportedByUserId: string;
  resolved: boolean;
  resolutionNote?: string | null;
  resolvedAt?: string | null;
}

export interface DistributionResponse {
  id: string;
  donationId: string;
  needId?: string | null;
  beneficiaryStructureId: string;
  allocatedQuantity: number;
  sourceType: string;
  distributionDate: string;
  donationDescription?: string | null;
  donationCondition?: ItemCondition | string | null;
  donationPickupCity?: string | null;
  donationNotes?: string | null;
  collectionTitle?: string | null;
  confirmed: boolean;
  confirmation?: ReceptionConfirmationDto | null;
  issue?: DeliveryIssueDto | null;
}

export interface PublicImpactSummary {
  totalNeeds: number;
  satisfiedNeeds: number;
  openNeeds: number;
  validatedStructures: number;
  totalMaterialUnits: number;
  totalPaypalAmountMad: number;
  confirmedDeliveries: number;
}

export interface AuditLogResponse {
  id: string;
  entityType: string;
  entityId: string;
  oldStatus?: string | null;
  newStatus: string;
  actorId?: string | null;
  changedAt: string;
  comment?: string | null;
}

export interface DailySnapshotResponse {
  snapshotDate: string;
  region: string;
  categoryName: string;
  satisfiedNeedsCount: number;
  pendingNeedsCount: number;
  totalMaterialUnits: number;
  totalPaypalAmount: number;
}

export interface DashboardResponse {
  totalNeeds: number;
  openNeeds: number;
  partiallyCoveredNeeds: number;
  satisfiedNeeds: number;
  validatedStructures: number;
  rejectedStructures: number;
  completedPaypalDonations: number;
  acceptedMaterialDonations: number;
  confirmedDeliveries: number;
  totalMaterialUnits: number;
  totalPaypalAmountMad: number;
  byRegion: Array<{ region: string; totalNeeds: number; satisfiedNeeds: number; openNeeds: number }>;
  byCategory: Array<{ categoryName: string; totalNeeds: number; coveredUnits: number; collectedMad: number }>;
  dailySnapshots: DailySnapshotResponse[];
  recentAuditLogs: AuditLogResponse[];
}

export type MediaType = 'IMAGE' | 'DOCUMENT';

export interface MediaFileResponse {
  id: string;
  structureId: string;
  type: MediaType;
  originalName: string;
  contentType: string;
  size: number;
  primaryImage: boolean;
  uploadedAt: string;
  downloadUrl: string;
}

export interface MediaSummaryResponse {
  imageCount: number;
  documentCount: number;
}

export interface ReceiptVerificationResponse {
  valid: boolean;
  receiptNumber: string;
  issuedAt: string;
  amount: number;
  currency: string;
  equivalentMad?: number | null;
  amountInWords: string;
  donorInitials: string;
  destination: string;
  paypalCaptureRef: string;
  status: string;
}
