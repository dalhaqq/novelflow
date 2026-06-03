"use client";

import { useQuery } from "@apollo/client";
import { useState, useCallback } from "react";
import { GET_EVENT_LOG } from "@/graphql/queries/novels";
import type { EventLogDto, EventLogConnection } from "@/lib/types";

// --------------- Event type → color token mapping ---------------

const BG_COLOR_CLASSES: Record<string, string> = {
  NovelCreated: "bg-event-created",
  CharacterAdded: "bg-event-character",
  CharacterKilled: "bg-event-killed",
  ChapterAdded: "bg-event-chapter",
  NovelPublished: "bg-event-published",
  NovelUnpublished: "bg-event-unpublished",
  NovelArchived: "bg-event-archived",
};

const BORDER_COLOR_CLASSES: Record<string, string> = {
  NovelCreated: "border-event-created",
  CharacterAdded: "border-event-character",
  CharacterKilled: "border-event-killed",
  ChapterAdded: "border-event-chapter",
  NovelPublished: "border-event-published",
  NovelUnpublished: "border-event-unpublished",
  NovelArchived: "border-event-archived",
};

const LABEL_COLOR_CLASSES: Record<string, string> = {
  NovelCreated: "bg-event-created/10 text-event-created",
  CharacterAdded: "bg-event-character/10 text-event-character",
  CharacterKilled: "bg-event-killed/10 text-event-killed",
  ChapterAdded: "bg-event-chapter/10 text-event-chapter",
  NovelPublished: "bg-event-published/10 text-event-published",
  NovelUnpublished: "bg-event-unpublished/10 text-event-unpublished",
  NovelArchived: "bg-event-archived/10 text-event-archived",
};

// --------------- Helpers ---------------

function relativeTime(isoString: string): string {
  const now = Date.now();
  const then = new Date(isoString).getTime();
  const diffSeconds = Math.floor((now - then) / 1000);

  if (diffSeconds < 60) return "just now";
  const minutes = Math.floor(diffSeconds / 60);
  if (minutes < 60) return `${minutes} minute${minutes !== 1 ? "s" : ""} ago`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} hour${hours !== 1 ? "s" : ""} ago`;
  const days = Math.floor(hours / 24);
  if (days < 30) return `${days} day${days !== 1 ? "s" : ""} ago`;
  const months = Math.floor(days / 30);
  if (months < 12) return `${months} month${months !== 1 ? "s" : ""} ago`;
  const years = Math.floor(days / 365);
  return `${years} year${years !== 1 ? "s" : ""} ago`;
}

function formatEventType(type: string): string {
  return type.replace(/([A-Z])/g, " $1").trim();
}

// --------------- Skeleton ---------------

const SKELETON_KEYS = ["skel-0", "skel-1", "skel-2", "skel-3"] as const;

function TimelineSkeleton() {
  return (
    <div className="space-y-6 animate-pulse">
      {SKELETON_KEYS.map((key, i) => (
        <div key={key} className="flex gap-4">
          <div className="flex flex-col items-center pt-1">
            <div className="w-3 h-3 rounded-full bg-gray-300 dark:bg-gray-600" />
            {i < SKELETON_KEYS.length - 1 && (
              <div className="w-0.5 flex-1 min-h-[3rem] bg-gray-200 dark:bg-gray-700 mt-1" />
            )}
          </div>
          <div className="flex-1 p-4 rounded-lg bg-gray-50 dark:bg-gray-800 space-y-2">
            <div className="h-4 w-24 bg-gray-200 dark:bg-gray-700 rounded" />
            <div className="h-3 w-40 bg-gray-200 dark:bg-gray-700 rounded" />
          </div>
        </div>
      ))}
    </div>
  );
}

// --------------- Empty State ---------------

function EmptyState() {
  return (
    <div className="flex flex-col items-center justify-center py-16 text-gray-500 dark:text-gray-400">
      <svg
        className="w-12 h-12 mb-3 opacity-40"
        fill="none"
        stroke="currentColor"
        viewBox="0 0 24 24"
        aria-hidden="true"
      >
        <path
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeWidth={1.5}
          d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"
        />
      </svg>
      <p className="text-sm font-medium">No events recorded yet</p>
      <p className="text-xs mt-1 opacity-60">
        Events will appear here as changes are made to this novel.
      </p>
    </div>
  );
}

// --------------- Event Card ---------------

function EventCard({ event, isLast }: { event: EventLogDto; isLast: boolean }) {
  const [expanded, setExpanded] = useState(false);
  const dotColor = BG_COLOR_CLASSES[event.eventType] ?? "bg-event-default";
  const borderColor = BORDER_COLOR_CLASSES[event.eventType] ?? "border-event-default";
  const labelColor =
    LABEL_COLOR_CLASSES[event.eventType] ??
    "bg-slate-100 text-slate-600 dark:bg-slate-700 dark:text-slate-300";

  return (
    <div className="flex gap-4">
      {/* Timeline column */}
      <div className="flex flex-col items-center pt-1.5 shrink-0">
        <div
          className={`w-3 h-3 rounded-full ring-2 ring-white dark:ring-gray-900 ${dotColor}`}
        />
        {!isLast && (
          <div className="w-0.5 flex-1 min-h-[3rem] bg-gray-200 dark:bg-gray-700 mt-1" />
        )}
      </div>

      {/* Content card */}
      <button
        type="button"
        onClick={() => setExpanded((prev) => !prev)}
        aria-expanded={expanded}
        className={`flex-1 min-w-0 p-4 rounded-lg border-l-4 cursor-pointer transition-colors duration-150 text-left
          bg-gray-50 dark:bg-gray-800 hover:bg-gray-100 dark:hover:bg-gray-750
          ${borderColor}`}
      >
        <div className="flex items-center justify-between mb-1">
          <span
            className={`inline-block text-xs font-semibold px-2 py-0.5 rounded-full ${labelColor}`}
          >
            {formatEventType(event.eventType)}
          </span>
          <span className="text-xs text-gray-400 dark:text-gray-500 tabular-nums">
            v{event.version}
          </span>
        </div>

        <p className="text-xs text-gray-500 dark:text-gray-400">
          {relativeTime(event.createdAt)}
        </p>

        {event.aggregateId && (
          <p className="text-xs text-gray-400 dark:text-gray-500 mt-1 truncate">
            <span className="font-mono text-gray-500 dark:text-gray-400">
              {event.aggregateId}
            </span>
          </p>
        )}

        {/* Expandable JSON data */}
        <div
          className={`mt-3 overflow-hidden rounded-md transition-all duration-200 ${
            expanded ? "max-h-96 opacity-100" : "max-h-0 opacity-0"
          }`}
        >
          <pre className="text-xs bg-white dark:bg-gray-900 border border-gray-200 dark:border-gray-700 rounded-md p-3 overflow-auto max-w-full font-mono whitespace-pre-wrap break-words text-gray-700 dark:text-gray-300">
            {JSON.stringify(event.data, null, 2)}
          </pre>
        </div>

        <div className="mt-2 text-xs text-gray-400 dark:text-gray-500">
          {expanded ? "Click to collapse" : "Click to view data"}
        </div>
      </button>
    </div>
  );
}

// --------------- Main Component ---------------

interface EventLogTimelineProps {
  aggregateId: string;
}

export default function EventLogTimeline({ aggregateId }: EventLogTimelineProps) {
  const { loading, error, data, fetchMore } = useQuery<{
    eventLog: EventLogConnection;
  }>(GET_EVENT_LOG, {
    variables: { aggregateId, first: 10 },
    notifyOnNetworkStatusChange: true,
  });

  const handleLoadMore = useCallback(() => {
    const pageInfo = data?.eventLog.pageInfo;
    if (pageInfo?.hasNextPage && pageInfo.endCursor) {
      fetchMore({
        variables: {
          aggregateId,
          first: 10,
          after: pageInfo.endCursor,
        },
      });
    }
  }, [data, fetchMore, aggregateId]);

  // Loading state
  if (loading && !data) {
    return (
      <div className="p-4">
        <TimelineSkeleton />
      </div>
    );
  }

  // Error state
  if (error) {
    return (
      <div className="p-4">
        <div className="rounded-lg border border-red-200 dark:border-red-800 bg-red-50 dark:bg-red-900/20 p-4">
          <p className="text-sm font-medium text-red-700 dark:text-red-400">
            Failed to load event log
          </p>
          <p className="text-xs text-red-600 dark:text-red-300 mt-1">
            {error.message}
          </p>
        </div>
      </div>
    );
  }

  const edges = data?.eventLog.edges ?? [];
  const pageInfo = data?.eventLog.pageInfo;

  // Empty state
  if (edges.length === 0) {
    return (
      <div className="p-4">
        <EmptyState />
      </div>
    );
  }

  return (
    <div className="p-4">
      {/* Header */}
      <div className="flex items-center justify-between mb-6">
        <h3 className="text-sm font-semibold text-gray-700 dark:text-gray-300">
          Event History
        </h3>
        <span className="text-xs text-gray-400 dark:text-gray-500">
          {edges.length} event{edges.length !== 1 ? "s" : ""}
        </span>
      </div>

      {/* Timeline */}
      <div className="relative">
        {edges.map((edge, index) => (
          <EventCard
            key={edge.node.eventId}
            event={edge.node}
            isLast={index === edges.length - 1 && !pageInfo?.hasNextPage}
          />
        ))}
      </div>

      {/* Load More */}
      {pageInfo?.hasNextPage && (
        <div className="flex justify-center mt-6">
          <button
            type="button"
            onClick={handleLoadMore}
            disabled={loading}
            className="px-4 py-2 text-sm font-medium text-gray-600 dark:text-gray-400
              bg-white dark:bg-gray-800 border border-gray-300 dark:border-gray-600
              rounded-lg hover:bg-gray-50 dark:hover:bg-gray-750
              disabled:opacity-50 disabled:cursor-not-allowed
              transition-colors duration-150"
          >
            {loading ? "Loading..." : "Load More"}
          </button>
        </div>
      )}

      {/* Loading indicator during fetchMore */}
      {loading && data && (
        <div className="mt-4">
          <TimelineSkeleton />
        </div>
      )}
    </div>
  );
}
