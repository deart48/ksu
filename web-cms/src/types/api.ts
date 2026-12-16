export interface ApiResponse<T> {
  success: boolean;
  data: T | null;
  message: string | null;
}

export interface UserDto {
  id: string;
  login: string;
  name: string;
  role: string;
  email?: string | null;
  birthDate?: string | null;
  avatarUrl?: string | null;
  avatarFullUrl?: string | null;
  streakDays: number;
  longestStreakDays: number;
}

export interface AuthResponse {
  success: boolean;
  token?: string | null;
  accessToken?: string | null;
  refreshToken?: string | null;
  expiresIn?: number | null;
  userId?: string | null;
  user?: UserDto | null;
  message?: string | null;
}

export interface AuthSession {
  accessToken: string;
  refreshToken: string;
  expiresAt: number | null;
  user: UserDto;
}

// ---- POI ----

export interface AdminPoiCollectionRefDto {
  collectionId: string;
  collectionTitle: string;
  orderIndex: number;
}

export interface AdminPoiDto {
  id: string;
  title: string;
  description: string;
  shortDescription: string | null;
  latitude: number;
  longitude: number;
  address: string | null;
  imageUrl: string | null;
  imageFullUrl: string | null;
  audioUrl: string | null;
  visitDurationMin: number;
  pointsReward: number;
  isActive: boolean;
  tagIds: string[];
  collections: AdminPoiCollectionRefDto[];
  viewsCount: number;
  checkInsCount: number;
  averageRating: number | null;
  ratingsCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface AdminPoiListResponse {
  items: AdminPoiDto[];
  total: number;
}

export interface AdminUpsertPoiRequest {
  id?: string | null;
  title: string;
  description: string;
  shortDescription?: string | null;
  latitude: number;
  longitude: number;
  address?: string | null;
  imageUrl?: string | null;
  audioUrl?: string | null;
  visitDurationMin: number;
  pointsReward: number;
  isActive: boolean;
  tagIds?: string[] | null;
  collectionId?: string | null;
  orderIndex?: number;
}

export interface DeleteResultDto {
  id: string;
  deleted: boolean;
  soft?: boolean;
}

// ---- Collections ----

export type CollectionDifficulty = 'easy' | 'medium' | 'hard';

export interface AdminCollectionDto {
  id: string;
  title: string;
  description: string | null;
  imageUrl: string | null;
  imageFullUrl: string | null;
  iconUrl: string | null;
  iconFullUrl: string | null;
  color: string;
  difficulty: string;
  estimatedTimeMinutes: number;
  orderIndex: number;
  isQuest: boolean;
  isActive: boolean;
  totalPois: number;
  activePois: number;
  createdAt: string;
}

export interface AdminCollectionPoiItemDto {
  poiId: string;
  title: string;
  shortDescription: string | null;
  latitude: number;
  longitude: number;
  imageUrl: string | null;
  imageFullUrl: string | null;
  visitDurationMin: number;
  pointsReward: number;
  isActive: boolean;
  orderIndex: number;
}

export interface AdminCollectionDetailDto {
  collection: AdminCollectionDto;
  pois: AdminCollectionPoiItemDto[];
}

export interface AdminCreateCollectionRequest {
  id?: string | null;
  title: string;
  description?: string | null;
  imageUrl?: string | null;
  iconUrl?: string | null;
  color: string;
  difficulty: string;
  estimatedTimeMinutes: number;
  orderIndex: number;
  isQuest: boolean;
  isActive: boolean;
  poiIds?: string[] | null;
}

export interface AdminUpdateCollectionRequest {
  title: string;
  description?: string | null;
  imageUrl?: string | null;
  iconUrl?: string | null;
  color: string;
  difficulty: string;
  estimatedTimeMinutes: number;
  orderIndex: number;
  isQuest: boolean;
  isActive: boolean;
}

export interface CollectionPoiOrderItem {
  poiId: string;
  orderIndex: number;
}

export interface UpdateCollectionPoisRequest {
  items?: CollectionPoiOrderItem[];
  poiIds?: string[];
}

export interface AddCollectionPoiRequest {
  poiId: string;
  orderIndex: number;
}

// ---- Tags ----

export interface TagDto {
  id: string;
  name: string;
  slug: string;
  category: string | null;
  poiCount: number;
}

export interface AdminTagUpsertRequest {
  id?: string | null;
  name: string;
  slug?: string | null;
  category?: string | null;
}

// ---- Achievements & Media ----

export interface AdminAchievementDto {
  id: string;
  title: string;
  description: string | null;
  iconUrl: string | null;
  iconFullUrl: string | null;
  pointsRequired: number;
  questsRequired: number;
  pointsReward: number;
}

export interface AdminMediaUploadResponse {
  relativePath: string;
  fullUrl: string;
  contentType: string;
  sizeBytes: number;
}

export type MediaCategory = 'points' | 'quests' | 'achievements';

// ---- Analytics & Anomalies ----

export interface AdminAnalyticsSummaryDto {
  totalPois: number;
  activePois: number;
  totalCollections: number;
  activeCollections: number;
  totalUsers: number;
  totalViews: number;
  windowViews: number;
  totalCheckIns: number;
  geoVerifiedCheckIns: number;
  overallConversionRate: number;
  totalGeoAnomalies: number;
}

export interface DailyViewStatDto {
  date: string;
  views: number;
  uniqueUsers: number;
  checkIns: number;
}

export interface PoiAnalyticsDto {
  poiId: string;
  title: string;
  isActive: boolean;
  viewsCount: number;
  uniqueViewersCount: number;
  checkInsCount: number;
  conversionRate: number;
  averageRating: number | null;
  ratingsCount: number;
}

export interface CollectionAnalyticsDto {
  collectionId: string;
  title: string;
  color: string;
  totalPois: number;
  viewsCount: number;
  checkInsCount: number;
  conversionRate: number;
}

export type AnomalyType = 'OUT_OF_RADIUS' | 'TELEPORT_SUSPECTED';

export interface AdminGeoAnomalyDto {
  id: string;
  userId: string;
  userLogin: string;
  userName: string;
  pointId: string;
  pointTitle: string;
  anomalyType: string;
  distanceToPointMeters: number;
  distanceFromPreviousMeters: number | null;
  elapsedSeconds: number | null;
  speedMps: number | null;
  details: string | null;
  createdAt: string;
}

export interface AdminAnalyticsOverviewDto {
  days: number;
  summary: AdminAnalyticsSummaryDto;
  dailyViews: DailyViewStatDto[];
  topPois: PoiAnalyticsDto[];
  topCollections: CollectionAnalyticsDto[];
  recentAnomalies: AdminGeoAnomalyDto[];
}

export interface AdminAnomaliesResponse {
  items: AdminGeoAnomalyDto[];
  total: number;
}
