"use client";

import { useState } from "react";
import { useParams } from "next/navigation";
import Link from "next/link";
import { useQuery, useMutation } from "@apollo/client";
import { GET_CHAPTER } from "@/graphql/queries/chapters";
import { GENERATE_CHAPTER } from "@/graphql/mutations/chapters";
import ChapterGenerationStream from "@/components/chapters/ChapterGenerationStream";
import { ChapterStatus, type ChapterDto, type CharacterDto } from "@/lib/types";

// --------------- Helpers ---------------

function StatusBadge({ status }: { status: ChapterStatus }) {
  const config: Record<ChapterStatus, { label: string; classes: string; animated?: boolean }> = {
    [ChapterStatus.PENDING]: {
      label: "Pending",
      classes: "bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-400",
    },
    [ChapterStatus.GENERATING]: {
      label: "Generating",
      classes: "bg-yellow-100 text-yellow-700 dark:bg-yellow-900/40 dark:text-yellow-300 animate-pulse",
      animated: true,
    },
    [ChapterStatus.COMPLETED]: {
      label: "Completed",
      classes: "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300",
    },
    [ChapterStatus.FAILED]: {
      label: "Failed",
      classes: "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300",
    },
  };
  const { label, classes } = config[status];
  return (
    <span className={`shrink-0 px-2.5 py-0.5 rounded-full text-xs font-semibold ${classes}`}>
      {label}
    </span>
  );
}

// --------------- Skeleton ---------------

function Skeleton() {
  return (
    <div className="min-h-screen bg-gray-50 dark:bg-gray-950">
      <div className="max-w-3xl mx-auto px-4 py-8 animate-pulse">
        <div className="h-4 w-32 bg-gray-200 dark:bg-gray-800 rounded mb-8" />
        <div className="h-8 w-2/3 bg-gray-200 dark:bg-gray-800 rounded-lg mb-4" />
        <div className="h-5 w-24 bg-gray-200 dark:bg-gray-800 rounded-full mb-8" />
        <div className="space-y-3">
          <div className="h-4 w-full bg-gray-200 dark:bg-gray-800 rounded" />
          <div className="h-4 w-5/6 bg-gray-200 dark:bg-gray-800 rounded" />
          <div className="h-4 w-4/6 bg-gray-200 dark:bg-gray-800 rounded" />
          <div className="h-4 w-full bg-gray-200 dark:bg-gray-800 rounded" />
          <div className="h-4 w-3/4 bg-gray-200 dark:bg-gray-800 rounded" />
        </div>
      </div>
    </div>
  );
}

// --------------- Error ---------------

function ErrorState() {
  return (
    <main className="min-h-screen bg-gray-50 dark:bg-gray-950 flex items-center justify-center px-4">
      <div className="text-center">
        <div className="w-16 h-16 mx-auto mb-4 rounded-full bg-rose-100 dark:bg-rose-900/40 flex items-center justify-center">
          <svg className="w-8 h-8 text-rose-500" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-2.5L13.732 4.5c-.77-.833-2.694-.833-3.464 0L3.34 16.5c-.77.833.192 2.5 1.732 2.5z" />
          </svg>
        </div>
        <h2 className="text-xl font-semibold text-gray-900 dark:text-gray-100 mb-2">
          Failed to load chapter
        </h2>
        <p className="text-sm text-gray-500 dark:text-gray-400 mb-6">
          The chapter could not be found or you don&apos;t have access.
        </p>
        <Link
          href="/novels"
          className="inline-flex px-4 py-2 rounded-lg font-medium text-sm
                     bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                     hover:bg-gray-800 dark:hover:bg-gray-200 transition-colors"
        >
          &larr; Back to Novels
        </Link>
      </div>
    </main>
  );
}

// --------------- Empty prose section ---------------

function EmptyContent() {
  return (
    <div className="text-center py-16 px-4 bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800">
      <div className="inline-flex items-center justify-center w-12 h-12 rounded-full bg-gray-100 dark:bg-gray-800 mb-4">
        <svg className="w-6 h-6 text-gray-400 dark:text-gray-500" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5} d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z" />
        </svg>
      </div>
      <h3 className="text-sm font-semibold text-gray-900 dark:text-gray-100 mb-1">
        No content yet
      </h3>
      <p className="text-xs text-gray-500 dark:text-gray-400">
        Click &quot;Generate&quot; to create chapter content with AI.
      </p>
    </div>
  );
}

// --------------- Page ---------------

export default function ChapterDetailPage() {
  const params = useParams();
  const chapterId = params.chapterId as string;
  const novelId = params.id as string;

  const { data, loading, error, refetch } = useQuery<{ chapter: ChapterDto & { characters: CharacterDto[] } }>(GET_CHAPTER, {
    variables: { id: chapterId },
    skip: !chapterId,
  });

  const [generateChapter, { loading: isGenerating }] = useMutation(GENERATE_CHAPTER);

  const chapter = data?.chapter;

  const handleGenerate = () => {
    generateChapter({
      variables: { input: { novelId, chapterId } },
      onCompleted: () => refetch(),
    }).catch(() => {});
  };

  // Loading
  if (loading) return <Skeleton />;

  // Error
  if (error || !chapter) return <ErrorState />;

  const isPending = chapter.status === ChapterStatus.PENDING;
  const isFailed = chapter.status === ChapterStatus.FAILED;
  const isGeneratingStatus = chapter.status === ChapterStatus.GENERATING;

  return (
    <main className="min-h-screen bg-gray-50 dark:bg-gray-950">
      <div className="max-w-3xl mx-auto px-4 py-8">
        {/* Back link */}
        <Link
          href={`/novels/${novelId}`}
          className="inline-flex items-center gap-1 text-sm text-gray-500 dark:text-gray-400
                     hover:text-gray-700 dark:hover:text-gray-200 transition-colors mb-6"
        >
          <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 19l-7-7 7-7" />
          </svg>
          Back to Novel
        </Link>

        {/* Header */}
        <div className="mb-8">
          <div className="flex items-start justify-between gap-4 mb-3">
            <div className="min-w-0 flex-1">
              <div className="flex items-center gap-2 mb-2">
                <span className="text-xs font-mono text-gray-400 dark:text-gray-500">
                  Chapter #{chapter.orderIndex}
                </span>
                {chapter.isSummarized && (
                  <span className="px-1.5 py-0.5 rounded text-[10px] font-medium bg-blue-100 text-blue-700 dark:bg-blue-900/40 dark:text-blue-300">
                    Summarized
                  </span>
                )}
              </div>
              <h1 className="text-2xl font-bold text-gray-900 dark:text-gray-100">
                {chapter.title}
              </h1>
            </div>
            <StatusBadge status={chapter.status} />
          </div>

          <div className="flex items-center gap-3">
            {(isPending || isFailed) && (
              <button
                type="button"
                onClick={handleGenerate}
                disabled={isGenerating}
                className={`px-4 py-2 rounded-lg font-medium text-sm transition-colors
                  ${isFailed
                    ? "bg-amber-100 text-amber-700 dark:bg-amber-900/40 dark:text-amber-300 hover:bg-amber-200 dark:hover:bg-amber-900/60"
                    : "bg-indigo-100 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-300 hover:bg-indigo-200 dark:hover:bg-indigo-900/60"
                  }
                  disabled:opacity-50 disabled:cursor-not-allowed
                  focus:outline-none focus:ring-2 focus:ring-indigo-400 focus:ring-offset-1`}
              >
                {isGenerating ? "Generating…" : isFailed ? "Retry Generate" : "Generate Content"}
              </button>
            )}

            {isGeneratingStatus && (
              <span className="flex items-center gap-2 text-sm text-yellow-600 dark:text-yellow-400">
                <span className="inline-block w-3 h-3 border-2 border-yellow-500 border-t-transparent rounded-full animate-spin" />
                AI is generating this chapter…
              </span>
            )}

            <p className="text-xs text-gray-400 dark:text-gray-500 ml-auto">
              Updated {new Date(chapter.updatedAt).toLocaleDateString()}
            </p>
          </div>

          {chapter.summary && (
            <div className="mt-6 p-4 bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800">
              <h3 className="text-xs font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider mb-2">
                Summary
              </h3>
              <p className="text-sm text-gray-700 dark:text-gray-300 italic leading-relaxed">
                {chapter.summary}
              </p>
            </div>
          )}
        </div>

        {/* Characters in this Chapter */}
        {chapter.characters && chapter.characters.length > 0 && (
          <section className="mb-8">
            <h2 className="text-sm font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider mb-3">
              Characters in this Chapter
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {chapter.characters.map((ch) => (
                <div
                  key={ch.id}
                  className="flex items-start gap-3 bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800 p-4"
                >
                  {/* Avatar */}
                  <div className="shrink-0 w-9 h-9 rounded-full bg-gray-100 dark:bg-gray-800 flex items-center justify-center text-sm font-semibold text-gray-500 dark:text-gray-400">
                    {ch.name.charAt(0).toUpperCase()}
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      <span className="font-medium text-sm text-gray-900 dark:text-gray-100 truncate">
                        {ch.name}
                      </span>
                      {!ch.isAlive && (
                        <span className="text-[10px] font-medium px-1.5 py-0.5 rounded bg-rose-100 text-rose-600 dark:bg-rose-900/40 dark:text-rose-400">
                          Deceased
                        </span>
                      )}
                    </div>
                    {ch.traits.length > 0 && (
                      <div className="flex flex-wrap gap-1 mt-1.5">
                        {ch.traits.map((trait) => (
                          <span
                            key={trait}
                            className="text-[10px] px-1.5 py-0.5 rounded bg-gray-100 dark:bg-gray-800 text-gray-500 dark:text-gray-400"
                          >
                            {trait}
                          </span>
                        ))}
                      </div>
                    )}
                    {ch.speechStyle && (
                      <p className="text-[10px] text-gray-400 dark:text-gray-500 mt-1 italic">
                        Speaks: {ch.speechStyle}
                      </p>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </section>
        )}

        {/* Content */}
        <section>
          <h2 className="text-sm font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider mb-4">
            Content
          </h2>

          {isGeneratingStatus ? (
            <ChapterGenerationStream
              chapterId={chapterId}
              novelId={novelId}
              isGenerating={true}
              initialContent={chapter.content ?? ""}
              onComplete={() => refetch()}
            />
          ) : chapter.content ? (
            <div className="bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800 p-6">
              <div className="prose prose-sm dark:prose-invert max-w-none text-gray-700 dark:text-gray-300 leading-relaxed whitespace-pre-wrap">
                {chapter.content}
              </div>
            </div>
          ) : (
            <EmptyContent />
          )}
        </section>

        <div className="mt-8 flex gap-6 text-xs text-gray-400 dark:text-gray-500">
          <span>Created {new Date(chapter.createdAt).toLocaleDateString()}</span>
          <span>Updated {new Date(chapter.updatedAt).toLocaleDateString()}</span>
        </div>
      </div>
    </main>
  );
}
