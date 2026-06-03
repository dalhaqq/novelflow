"use client";

import { useSubscription } from "@apollo/client";
import { useState, useEffect, useRef, useCallback } from "react";
import {
  CHAPTER_TEXT_STREAM,
  CHAPTER_STATUS_CHANGED,
} from "@/graphql/subscriptions/chapter";
import { ChapterStatus } from "@/lib/types";

// =============================================================================
// Props
// =============================================================================

export interface ChapterGenerationStreamProps {
  /** ID of the chapter being generated */
  chapterId: string;
  /** ID of the parent novel (required for status subscription) */
  novelId: string;
  /** Whether the chapter is currently in a generation flow */
  isGenerating: boolean;
  /** Callback to trigger a regenerate mutation (shown when FAILED) */
  onRetry?: (chapterId: string) => void;
  /** Pre-populated content to display (e.g. from a query before streaming) */
  initialContent?: string;
  /** Called when generation completes — parent should refetch the chapter */
  onComplete?: () => void;
}

// =============================================================================
// Status configuration
// =============================================================================

const STATUS_MAP: Record<
  ChapterStatus,
  { label: string; dotBg: string; icon: string }
> = {
  [ChapterStatus.PENDING]: {
    label: "Pending",
    dotBg: "bg-slate-400 dark:bg-slate-500",
    icon: "\u25CB", // ○
  },
  [ChapterStatus.GENERATING]: {
    label: "Generating",
    dotBg: "bg-amber-400 dark:bg-amber-500 animate-pulse",
    icon: "\u25CF", // ●
  },
  [ChapterStatus.COMPLETED]: {
    label: "Completed",
    dotBg: "bg-emerald-500 dark:bg-emerald-400",
    icon: "\u2713", // ✓
  },
  [ChapterStatus.FAILED]: {
    label: "Failed",
    dotBg: "bg-red-500 dark:bg-red-400",
    icon: "\u2715", // ✕
  },
};

// =============================================================================
// Estimated target length for progress calculation (characters)
// =============================================================================

const ESTIMATED_TARGET_LENGTH = 3000;

// =============================================================================
// Hook: text stream subscription
// =============================================================================

function useChapterTextStream(
  chapterId: string,
  isGenerating: boolean,
): {
  text: string;
  chunkCount: number;
  error: Error | null;
} {
  const [text, setText] = useState<string>("");
  const [chunkCount, setChunkCount] = useState(0);
  const [error, setError] = useState<Error | null>(null);

  useSubscription<{ chapterTextStream: string }>(
    CHAPTER_TEXT_STREAM,
    {
      variables: { chapterId },
      skip: !isGenerating,
      onData: ({ data: result }) => {
        const chunk = result.data?.chapterTextStream;
        if (chunk) {
          setText((prev) => prev + chunk);
          setChunkCount((c) => c + 1);
        }
      },
      onError: (subscriptionError) => {
        console.warn("[ChapterGenerationStream] Text stream error:", {
          chapterId,
          error: subscriptionError.message,
          timestamp: new Date().toISOString(),
        });
        setError(subscriptionError);
      },
    },
  );

  return { text, chunkCount, error };
}

// =============================================================================
// Hook: status change subscription
// =============================================================================

function useChapterStatus(
  novelId: string,
  chapterId: string,
): {
  status: ChapterStatus;
  finalContent: string | null;
  error: Error | null;
} {
  const [status, setStatus] = useState<ChapterStatus>(ChapterStatus.PENDING);
  const [finalContent, setFinalContent] = useState<string | null>(null);
  const [error, setError] = useState<Error | null>(null);

  useSubscription<{
    chapterStatusChanged: { chapterId: string; status: ChapterStatus };
  }>(
    CHAPTER_STATUS_CHANGED,
    {
      variables: { chapterId },
      onData: ({ data: result }) => {
        const change = result.data?.chapterStatusChanged;
        if (change && change.chapterId === chapterId) {
          setStatus(change.status);
        }
      },
      onError: (subscriptionError) => {
        console.warn("[ChapterGenerationStream] Status stream error:", {
          novelId,
          chapterId,
          error: subscriptionError.message,
          timestamp: new Date().toISOString(),
        });
        setError(subscriptionError);
      },
    },
  );

  return { status, finalContent, error };
}

// =============================================================================
// Inline sub-components
// =============================================================================

function ProgressBar({ percent }: { percent: number }) {
  return (
    <div className="h-1 bg-gray-100 dark:bg-gray-800">
      <div
        className="h-full bg-amber-400 dark:bg-amber-500 transition-all duration-700 ease-out"
        style={{ width: `${Math.min(percent, 100)}%` }}
        role="progressbar"
        aria-valuenow={percent}
        aria-valuemin={0}
        aria-valuemax={100}
      />
    </div>
  );
}

function EmptyState({
  status,
}: {
  status: ChapterStatus;
}) {
  const message =
    status === ChapterStatus.PENDING
      ? "Waiting for generation to start..."
      : status === ChapterStatus.GENERATING
        ? "Generating content..."
        : status === ChapterStatus.FAILED
          ? "Generation failed."
          : "No content yet.";

  return (
    <span className="text-gray-400 dark:text-gray-500 italic">{message}</span>
  );
}

// =============================================================================
// Main component
// =============================================================================

export default function ChapterGenerationStream({
  chapterId,
  novelId,
  isGenerating,
  onRetry,
  onComplete,
  initialContent = "",
}: ChapterGenerationStreamProps) {
  // --------------- Subscriptions ---------------

  const {
    text: streamText,
    chunkCount,
    error: textStreamError,
  } = useChapterTextStream(chapterId, isGenerating);

  const {
    status,
    finalContent,
    error: statusError,
  } = useChapterStatus(novelId, chapterId);

  // --------------- Derived state ---------------

  const displayText = finalContent ?? (streamText || initialContent);
  const combinedError = textStreamError ?? (statusError ?? null);

  // Notify parent when generation completes so it can refetch full content
  useEffect(() => {
    if (status === ChapterStatus.COMPLETED) {
      onComplete?.();
    }
  }, [status, onComplete]);

  // --------------- Auto-scroll ---------------

  const scrollRef = useRef<HTMLDivElement>(null);

  // Auto-scroll on every render when streaming
  useEffect(() => {
    const el = scrollRef.current;
    if (el) {
      el.scrollTop = el.scrollHeight;
    }
  });

  // --------------- Progress ---------------

  const progressPercent = (() => {
    if (status === ChapterStatus.COMPLETED) return 100;
    if (status === ChapterStatus.FAILED) return 100;
    if (!isGenerating || !displayText) return 0;
    // Estimate progress based on accumulated text length vs estimated target
    return Math.min(Math.round((displayText.length / ESTIMATED_TARGET_LENGTH) * 100), 98);
  })();

  const cfg = STATUS_MAP[status];

  // --------------- Handlers ---------------

  const handleRetry = useCallback(() => {
    if (onRetry) onRetry(chapterId);
  }, [onRetry, chapterId]);

  // --------------- Render ---------------

  return (
    <div className="bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800 shadow-sm overflow-hidden">
      {/* ---- Status header ---- */}
      <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200 dark:border-gray-800">
        <div className="flex items-center gap-3 min-w-0">
          {/* Pulsing dot */}
          <span
            className={`inline-block w-2.5 h-2.5 rounded-full flex-shrink-0 ${cfg.dotBg}`}
            aria-hidden="true"
          />

          {/* Status label */}
          <span className="text-sm font-medium text-gray-700 dark:text-gray-300 whitespace-nowrap">
            {cfg.label}
          </span>

          {/* Progress percentage (shown during generation) */}
          {status === ChapterStatus.GENERATING && (
            <span className="text-xs tabular-nums text-gray-400 dark:text-gray-500 whitespace-nowrap">
              {progressPercent}%
            </span>
          )}

          {/* Character count during generation */}
          {status === ChapterStatus.GENERATING && displayText.length > 0 && (
            <span className="text-xs text-gray-400 dark:text-gray-500 truncate hidden sm:inline">
              {displayText.length.toLocaleString()} chars
            </span>
          )}
        </div>

        {/* Retry button */}
        {status === ChapterStatus.FAILED && onRetry && (
          <button
            type="button"
            onClick={handleRetry}
            className="px-4 py-1.5 rounded-lg text-sm font-medium
                       bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                       hover:bg-gray-800 dark:hover:bg-gray-200
                       focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                       focus:ring-offset-2 dark:focus:ring-offset-gray-900
                       transition-colors flex-shrink-0"
          >
            Regenerate
          </button>
        )}
      </div>

      {/* ---- Progress bar ---- */}
      {status === ChapterStatus.GENERATING && (
        <ProgressBar percent={progressPercent} />
      )}

      {/* ---- Error banner ---- */}
      {combinedError && (
        <div className="mx-6 mt-4 p-3 rounded-lg bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800">
          <div className="flex items-start gap-2">
            <span className="text-red-500 dark:text-red-400 text-sm mt-0.5" aria-hidden="true">
              {STATUS_MAP[ChapterStatus.FAILED].icon}
            </span>
            <p className="text-sm text-red-700 dark:text-red-300">
              {combinedError.message}
            </p>
          </div>
        </div>
      )}

      {/* ---- Failure message (when status is FAILED but no subscription error) ---- */}
      {status === ChapterStatus.FAILED && !combinedError && (
        <div className="mx-6 mt-4 p-3 rounded-lg bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800">
          <div className="flex items-start gap-2">
            <span className="text-red-500 dark:text-red-400 text-sm mt-0.5" aria-hidden="true">
              {cfg.icon}
            </span>
            <p className="text-sm text-red-700 dark:text-red-300">
              Chapter generation failed. You can try regenerating or check the server logs for details.
            </p>
          </div>
        </div>
      )}

      {/* ---- Text display area ---- */}
      <div
        ref={scrollRef}
        className="px-6 py-4 max-h-96 overflow-y-auto font-mono text-sm leading-relaxed
                   text-gray-800 dark:text-gray-200 whitespace-pre-wrap break-words"
      >
        {displayText ? (
          <>
            {displayText}
            {/* Blinking cursor during generation */}
            {status === ChapterStatus.GENERATING && (
              <span className="inline-block w-2 h-4 ml-0.5 bg-amber-400 dark:bg-amber-500 animate-pulse align-middle" />
            )}
          </>
        ) : (
          <EmptyState status={status} />
        )}
      </div>
    </div>
  );
}
