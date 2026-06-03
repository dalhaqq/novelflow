"use client";

import { useState, useCallback, useEffect } from "react";
import { useRouter } from "next/navigation";
import { useQuery } from "@apollo/client";
import { useAuth } from "@/contexts/AuthContext";
import { GET_NOVELS } from "@/graphql/queries/novels";
import { NovelCard } from "@/components/novels/NovelCard";
import { CreateNovelForm } from "@/components/novels/CreateNovelForm";
import type { NovelConnection, NovelDto } from "@/lib/types";

const PAGE_SIZE = 12;

export default function NovelsPage() {
  const router = useRouter();
  const { isAuthenticated, hydrated } = useAuth();
  const [modalOpen, setModalOpen] = useState(false);

  // --------------- Query ---------------

  const { data, loading, error, fetchMore, refetch } = useQuery<{
    novels: NovelConnection;
  }>(GET_NOVELS, {
    variables: { first: PAGE_SIZE },
    skip: !isAuthenticated,
  });

  // --------------- Derive state ---------------

  const novels: NovelDto[] =
    data?.novels.edges.map((e) => e.node) ?? [];
  const pageInfo = data?.novels.pageInfo;
  const totalCount = data?.novels.totalCount ?? 0;
  const hasMore = pageInfo?.hasNextPage ?? false;

  // --------------- Load more ---------------

  const handleLoadMore = useCallback(() => {
    if (!pageInfo?.endCursor) return;
    fetchMore({
      variables: { first: PAGE_SIZE, after: pageInfo.endCursor },
    });
  }, [fetchMore, pageInfo?.endCursor]);

  // --------------- Novel created ---------------

  const handleCreated = useCallback(
    (_novel: NovelDto) => {
      refetch();
    },
    [refetch]
  );

  // --------------- Auth guard ---------------

  useEffect(() => {
    if (hydrated && !isAuthenticated) {
      router.replace("/login");
    }
  }, [hydrated, isAuthenticated, router]);

  if (!hydrated) {
    return (
      <main className="min-h-screen flex items-center justify-center px-4">
        <div className="flex flex-col items-center gap-4">
          <div className="w-10 h-10 border-4 border-gray-200 dark:border-gray-700 border-t-gray-900 dark:border-t-gray-100 rounded-full animate-spin" />
        </div>
      </main>
    );
  }

  if (!isAuthenticated) {
    return (
      <main className="min-h-screen flex items-center justify-center px-4">
        <p className="text-sm text-gray-500 dark:text-gray-400">
          Redirecting...
        </p>
      </main>
    );
  }

  // --------------- Loading state ---------------

  if (loading) {
    return (
      <main className="min-h-screen flex items-center justify-center px-4">
        <div className="flex flex-col items-center gap-4">
          <div
            className="w-10 h-10 border-4 border-gray-200 dark:border-gray-700
                        border-t-gray-900 dark:border-t-gray-100 rounded-full animate-spin"
          />
          <p className="text-sm text-gray-500 dark:text-gray-400">
            Loading novels...
          </p>
        </div>
      </main>
    );
  }

  // --------------- Error state ---------------

  if (error) {
    return (
      <main className="min-h-screen flex items-center justify-center px-4">
        <div
          className="w-full max-w-md bg-white dark:bg-gray-900 rounded-xl shadow-lg
                     border border-gray-200 dark:border-gray-800 p-8 text-center"
        >
          <div
            className="inline-flex items-center justify-center w-12 h-12 rounded-full
                       bg-red-100 dark:bg-red-900/30 mb-4"
          >
            <svg
              className="w-6 h-6 text-red-600 dark:text-red-400"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
              aria-hidden="true"
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-2.5L13.732 4.5c-.77-.833-2.694-.833-3.464 0L3.34 16.5c-.77.833.192 2.5 1.732 2.5z"
              />
            </svg>
          </div>
          <h3 className="text-lg font-semibold text-gray-900 dark:text-gray-100 mb-2">
            Failed to load novels
          </h3>
          <p className="text-sm text-gray-500 dark:text-gray-400 mb-4">
            {error.message}
          </p>
          <button
            type="button"
            onClick={() => refetch()}
            className="py-2.5 px-6 rounded-lg font-medium text-sm
                       bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                       hover:bg-gray-800 dark:hover:bg-gray-200
                       focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                       focus:ring-offset-2 dark:focus:ring-offset-gray-900
                       transition-colors"
          >
            Try Again
          </button>
        </div>
      </main>
    );
  }

  // --------------- Normal render ---------------

  return (
    <main className="min-h-screen px-4 py-8">
      <div className="max-w-6xl mx-auto">
        {/* Header row */}
        <div className="flex items-center justify-between mb-8">
          <div>
            <h1 className="text-2xl font-bold text-gray-900 dark:text-gray-100">
              My Novels
            </h1>
            {totalCount > 0 && (
              <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                {totalCount} {totalCount === 1 ? "novel" : "novels"}
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={() => setModalOpen(true)}
            className="py-2.5 px-5 rounded-lg font-medium text-sm
                       bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                       hover:bg-gray-800 dark:hover:bg-gray-200
                       focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                       focus:ring-offset-2 dark:focus:ring-offset-gray-900
                       transition-colors"
          >
            + Create Novel
          </button>
        </div>

        {/* Empty state */}
        {novels.length === 0 ? (
          <div
            className="flex flex-col items-center justify-center py-24
                       bg-white dark:bg-gray-900 rounded-xl shadow-lg
                       border border-gray-200 dark:border-gray-800"
          >
            <div
              className="inline-flex items-center justify-center w-16 h-16 rounded-full
                         bg-gray-100 dark:bg-gray-800 mb-5"
            >
              <svg
                className="w-8 h-8 text-gray-400 dark:text-gray-500"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={1.5}
                  d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"
                />
              </svg>
            </div>
            <h3 className="text-lg font-semibold text-gray-900 dark:text-gray-100 mb-2">
              No novels yet
            </h3>
            <p className="text-sm text-gray-500 dark:text-gray-400 mb-6">
              Create your first novel to get started.
            </p>
            <button
              type="button"
              onClick={() => setModalOpen(true)}
              className="py-2.5 px-5 rounded-lg font-medium text-sm
                         bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                         hover:bg-gray-800 dark:hover:bg-gray-200
                         focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                         focus:ring-offset-2 dark:focus:ring-offset-gray-900
                         transition-colors"
            >
              + Create Novel
            </button>
          </div>
        ) : (
          <>
            {/* Novels grid */}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {novels.map((novel) => (
                <NovelCard key={novel.id} novel={novel} />
              ))}
            </div>

            {/* Load More */}
            {hasMore && (
              <div className="mt-8 text-center">
                <button
                  type="button"
                  onClick={handleLoadMore}
                  className="py-2.5 px-6 rounded-lg font-medium text-sm
                             bg-gray-100 text-gray-700 dark:bg-gray-800 dark:text-gray-300
                             hover:bg-gray-200 dark:hover:bg-gray-700
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             transition-colors"
                >
                  Load More
                </button>
              </div>
            )}
          </>
        )}

        {/* Create modal */}
        <CreateNovelForm
          open={modalOpen}
          onClose={() => setModalOpen(false)}
          onCreated={handleCreated}
        />
      </div>
    </main>
  );
}
