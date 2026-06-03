"use client";

import { useState } from "react";
import { useMutation } from "@apollo/client";
import { NovelStatus, type NovelDto } from "@/lib/types";
import { PUBLISH_NOVEL, UNPUBLISH_NOVEL, ARCHIVE_NOVEL } from "@/graphql/mutations/novels";

interface NovelActionsProps {
  novel: NovelDto;
  onRefresh: () => void;
}

export default function NovelActions({ novel, onRefresh }: NovelActionsProps) {
  const [showArchiveConfirm, setShowArchiveConfirm] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const [publishNovel, { loading: publishing }] = useMutation(PUBLISH_NOVEL, {
    variables: { input: { novelId: novel.id } },
    onCompleted: () => onRefresh(),
    onError: (err) => setActionError(err.message),
  });

  const [unpublishNovel, { loading: unpublishing }] = useMutation(UNPUBLISH_NOVEL, {
    variables: { input: { novelId: novel.id } },
    onCompleted: () => onRefresh(),
    onError: (err) => setActionError(err.message),
  });

  const [archiveNovel, { loading: archiving }] = useMutation(ARCHIVE_NOVEL, {
    variables: { input: { novelId: novel.id } },
    onCompleted: () => onRefresh(),
    onError: (err) => setActionError(err.message),
  });

  const isBusy = publishing || unpublishing || archiving;

  return (
    <div className="flex flex-col gap-2">
      {actionError && (
        <div className="text-sm text-rose-600 dark:text-rose-400 bg-rose-50 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-800 rounded-lg px-3 py-2">
          {actionError}
          <button
            type="button"
            onClick={() => setActionError(null)}
            className="ml-2 text-xs underline hover:no-underline"
          >
            Dismiss
          </button>
        </div>
      )}
      <div className="flex flex-wrap gap-2">
      {/* Publish — only when DRAFT */}
      {novel.status === NovelStatus.DRAFT && (
        <button
          type="button"
          onClick={() => publishNovel()}
          disabled={isBusy}
          className="px-4 py-2 rounded-lg font-medium text-sm
                     bg-emerald-600 text-white
                     hover:bg-emerald-700
                     focus:outline-none focus:ring-2 focus:ring-emerald-400 focus:ring-offset-2
                     disabled:opacity-50 disabled:cursor-not-allowed
                     transition-colors"
        >
          {publishing ? "Publishing…" : "Publish"}
        </button>
      )}

      {/* Unpublish — only when PUBLISHED */}
      {novel.status === NovelStatus.PUBLISHED && (
        <button
          type="button"
          onClick={() => unpublishNovel()}
          disabled={isBusy}
          className="px-4 py-2 rounded-lg font-medium text-sm
                     bg-amber-500 text-white
                     hover:bg-amber-600
                     focus:outline-none focus:ring-2 focus:ring-amber-400 focus:ring-offset-2
                     disabled:opacity-50 disabled:cursor-not-allowed
                     transition-colors"
        >
          {unpublishing ? "Unpublishing…" : "Unpublish"}
        </button>
      )}

      {/* Download EPUB — only when PUBLISHED */}
      {novel.status === NovelStatus.PUBLISHED && (
        <a
          href={`http://localhost:8080/api/v1/novels/${novel.id}/epub?token=${encodeURIComponent(localStorage.getItem("token") ?? "")}`}
          download={`${novel.title.replace(/[^a-zA-Z0-9-_ ]/g, "")}.epub`}
          className="px-4 py-2 rounded-lg font-medium text-sm
                     bg-indigo-600 text-white
                     hover:bg-indigo-700
                     focus:outline-none focus:ring-2 focus:ring-indigo-400 focus:ring-offset-2
                     transition-colors
                     inline-flex items-center gap-2"
        >
          Download EPUB
        </a>
      )}

      {/* Archive — always available unless already ARCHIVED */}
      {novel.status !== NovelStatus.ARCHIVED && (
        <>
          <button
            type="button"
            onClick={() => setShowArchiveConfirm(true)}
            disabled={isBusy}
            className="px-4 py-2 rounded-lg font-medium text-sm
                       bg-gray-200 dark:bg-gray-700 text-gray-700 dark:text-gray-300
                       hover:bg-gray-300 dark:hover:bg-gray-600
                       focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                       disabled:opacity-50 disabled:cursor-not-allowed
                       transition-colors"
          >
            Archive
          </button>

          {/* Archive confirmation modal */}
          {showArchiveConfirm && (
            <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
              {/* Backdrop */}
              <button
                type="button"
                aria-label="Close dialog"
                className="absolute inset-0 bg-black/50 border-0 cursor-default"
                onClick={() => setShowArchiveConfirm(false)}
              />
              {/* Dialog */}
              <div className="relative bg-white dark:bg-gray-900 rounded-xl shadow-xl border border-gray-200 dark:border-gray-800 p-6 max-w-sm w-full">
                <h3 className="text-lg font-semibold text-gray-900 dark:text-gray-100 mb-2">
                  Archive Novel
                </h3>
                <p className="text-sm text-gray-600 dark:text-gray-400 mb-6">
                  Are you sure you want to archive &ldquo;{novel.title}&rdquo;? This action cannot be easily undone.
                </p>
                <div className="flex gap-3 justify-end">
                  <button
                    type="button"
                    onClick={() => setShowArchiveConfirm(false)}
                    disabled={archiving}
                    className="px-4 py-2 rounded-lg font-medium text-sm
                               bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300
                               hover:bg-gray-200 dark:hover:bg-gray-700
                               focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                               transition-colors"
                  >
                    Cancel
                  </button>
                  <button
                    type="button"
                    onClick={() => archiveNovel()}
                    disabled={archiving}
                    className="px-4 py-2 rounded-lg font-medium text-sm
                               bg-rose-600 text-white
                               hover:bg-rose-700
                               focus:outline-none focus:ring-2 focus:ring-rose-400 focus:ring-offset-2
                               disabled:opacity-50 disabled:cursor-not-allowed
                               transition-colors"
                  >
                    {archiving ? "Archiving…" : "Archive"}
                  </button>
                </div>
              </div>
            </div>
          )}
        </>
      )}
    </div>
    </div>
  );
}
