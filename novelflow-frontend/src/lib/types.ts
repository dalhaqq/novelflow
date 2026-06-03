// =============================================================================
// NovelFlow — Shared TypeScript types matching backend GraphQL schema
// =============================================================================

// --------------- Enums ---------------

export enum NovelStatus {
  DRAFT = "DRAFT",
  PUBLISHED = "PUBLISHED",
  ARCHIVED = "ARCHIVED",
}

export enum ChapterStatus {
  PENDING = "PENDING",
  GENERATING = "GENERATING",
  COMPLETED = "COMPLETED",
  FAILED = "FAILED",
}

// --------------- Auth ---------------

export interface UserDto {
  id: string;
  email: string;
}

export interface AuthPayload {
  token: string;
  user: UserDto;
}

export interface LoginInput {
  email: string;
  password: string;
}

export interface RegisterInput {
  email: string;
  password: string;
}

// --------------- Novel ---------------

export interface NovelDto {
  id: string;
  title: string;
  genre: string;
  authorId: string;
  status: NovelStatus;
  chapterCount: number;
  createdAt: string;
  updatedAt: string;
}

// --------------- Character ---------------

export interface CharacterDto {
  id: string;
  novelId: string;
  name: string;
  traits: string[];
  backstory: string | null;
  speechStyle: string | null;
  isAlive: boolean;
}

// --------------- Chapter ---------------

export interface ChapterDto {
  id: string;
  novelId: string;
  orderIndex: number;
  title: string;
  content: string | null;
  status: ChapterStatus;
  summary: string | null;
  isSummarized: boolean;
  createdAt: string;
  updatedAt: string;
}

// --------------- Chapter Stream ---------------

export interface ChapterContentChunk {
  chapterId: string;
  chunk: string;
  offset: number;
}

// --------------- Novel Summary ---------------

export interface NovelSummaryDto {
  id: string;
  novelId: string;
  fromChapter: number;
  toChapter: number;
  summaryText: string;
  createdAt: string;
}

// --------------- Event Log ---------------

export interface EventLogDto {
  eventId: string;
  aggregateId: string;
  eventType: string;
  version: number;
  data: Record<string, unknown>;
  createdAt: string;
}

// --------------- Pagination ---------------

export interface PageInfo {
  hasNextPage: boolean;
  hasPreviousPage: boolean;
  startCursor: string | null;
  endCursor: string | null;
}

export interface NovelConnection {
  edges: NovelEdge[];
  pageInfo: PageInfo;
  totalCount: number;
}

export interface NovelEdge {
  node: NovelDto;
  cursor: string;
}

export interface EventLogConnection {
  edges: EventLogEdge[];
  pageInfo: PageInfo;
  totalCount: number;
}

export interface EventLogEdge {
  node: EventLogDto;
  cursor: string;
}

// --------------- Input types ---------------

export interface CreateNovelInput {
  title: string;
  genre: string;
}

export interface AddCharacterInput {
  novelId: string;
  name: string;
  traits: string[];
  backstory?: string;
  speechStyle?: string;
}

export interface AddChapterInput {
  novelId: string;
  title: string;
  orderIndex: number;
  characterIds: string[];
  flashbackCharacterIds?: string[];
  plot?: string;
}

export interface GenerateChapterInput {
  novelId: string;
  chapterId: string;
  instruction?: string;
}

export interface KillCharacterInput {
  novelId: string;
  characterId: string;
  killedInChapterId?: string;
}

export interface PublishNovelInput {
  novelId: string;
}

export type UnpublishNovelInput = PublishNovelInput;
