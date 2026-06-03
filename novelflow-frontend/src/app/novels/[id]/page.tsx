"use client";

import { useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { useQuery } from "@apollo/client";
import { GET_NOVEL } from "@/graphql/queries/novels";
import { NovelStatus, type NovelDto, type CharacterDto, type ChapterDto } from "@/lib/types";
import NovelActions from "@/components/novels/NovelActions";
import CharacterSection from "@/components/novels/CharacterSection";
import ChapterSection from "@/components/novels/ChapterSection";
import EventLogTimeline from "@/components/events/EventLogTimeline";

type Tab = "characters" | "chapters" | "events";

// --------------- Extended novel type with nested data ---------------

interface NovelWithDetails extends NovelDto {
  characters: CharacterDto[];
  chapters: ChapterDto[];
}

// --------------- Helpers ---------------

function StatusBadge({ status }: { status: NovelStatus }) {
  const config: Record<NovelStatus, { label: string; classes: string }> = {
    [NovelStatus.DRAFT]: {
      label: "Draft",
      classes: "bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-400",
    },
    [NovelStatus.PUBLISHED]: {
      label: "Published",
      classes: "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300",
    },
    [NovelStatus.ARCHIVED]: {
      label: "Archived",
      classes: "bg-amber-100 text-amber-700 dark:bg-amber-900/40 dark:text-amber-300",
    },
  };
  const { label, classes } = config[status];
  return (
    <span className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${classes}`}>
      {label}
    </span>
  );
}

function GenreBadge({ genre }: { genre: string }) {
  const genreColors: Record<string, string> = {
    fantasy: "bg-violet-100 text-violet-700 dark:bg-violet-900/40 dark:text-violet-300",
    "sci-fi": "bg-cyan-100 text-cyan-700 dark:bg-cyan-900/40 dark:text-cyan-300",
    romance: "bg-pink-100 text-pink-700 dark:bg-pink-900/40 dark:text-pink-300",
    mystery: "bg-indigo-100 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-300",
    horror: "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300",
    thriller: "bg-orange-100 text-orange-700 dark:bg-orange-900/40 dark:text-orange-300",
    historical: "bg-amber-100 text-amber-700 dark:bg-amber-900/40 dark:text-amber-300",
    adventure: "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300",
  };
  const key = genre.toLowerCase();
  const classes =
    genreColors[key] ??
    "bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-400";
  return (
    <span className={`px-2.5 py-0.5 rounded-full text-xs font-medium ${classes}`}>
      {genre}
    </span>
  );
}

// --------------- Skeleton ---------------

function Skeleton() {
  return (
    <div className="min-h-screen bg-gray-50 dark:bg-gray-950">
      <div className="max-w-4xl mx-auto px-4 py-8">
        {/* Header skeleton */}
        <div className="mb-8 space-y-4 animate-pulse">
          <div className="h-8 w-2/3 bg-gray-200 dark:bg-gray-800 rounded-lg" />
          <div className="flex gap-3">
            <div className="h-6 w-16 bg-gray-200 dark:bg-gray-800 rounded-full" />
            <div className="h-6 w-20 bg-gray-200 dark:bg-gray-800 rounded-full" />
            <div className="h-6 w-24 bg-gray-200 dark:bg-gray-800 rounded-full" />
          </div>
        </div>
        {/* Tab bar skeleton */}
        <div className="flex gap-1 mb-6 border-b border-gray-200 dark:border-gray-800">
          <div className="h-10 w-24 bg-gray-200 dark:bg-gray-800 rounded-t-lg" />
          <div className="h-10 w-24 bg-gray-200 dark:bg-gray-800 rounded-t-lg" />
          <div className="h-10 w-24 bg-gray-200 dark:bg-gray-800 rounded-t-lg" />
        </div>
        {/* Content skeleton */}
        <div className="space-y-3">
          <div className="h-20 bg-gray-200 dark:bg-gray-800 rounded-xl" />
          <div className="h-20 bg-gray-200 dark:bg-gray-800 rounded-xl" />
          <div className="h-20 bg-gray-200 dark:bg-gray-800 rounded-xl" />
        </div>
      </div>
    </div>
  );
}

// --------------- Error ---------------

function ErrorState({ message }: { message: string }) {
  return (
    <main className="min-h-screen bg-gray-50 dark:bg-gray-950 flex items-center justify-center px-4">
      <div className="text-center">
        <div className="w-16 h-16 mx-auto mb-4 rounded-full bg-rose-100 dark:bg-rose-900/40 flex items-center justify-center">
          <svg
            className="w-8 h-8 text-rose-500"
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
        <h2 className="text-xl font-semibold text-gray-900 dark:text-gray-100 mb-2">
          {message}
        </h2>
        <p className="text-sm text-gray-500 dark:text-gray-400 mb-6">
          The novel you&apos;re looking for doesn&apos;t exist or has been removed.
        </p>
        <Link
          href="/novels"
          className="inline-flex px-4 py-2 rounded-lg font-medium text-sm
                     bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                     hover:bg-gray-800 dark:hover:bg-gray-200
                     focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                     transition-colors"
        >
          &larr; Back to Novels
        </Link>
      </div>
    </main>
  );
}

// --------------- Page ---------------

export default function NovelDetailPage() {
  const params = useParams();
  const router = useRouter();
  const id = params.id as string;

  const [activeTab, setActiveTab] = useState<Tab>("chapters");

  const { data, loading, error, refetch } = useQuery<{ novel: NovelWithDetails }>(GET_NOVEL, {
    variables: { id },
    skip: !id,
    fetchPolicy: "cache-and-network",
  });

  // Redirect if novel not found (null response)
  if (!loading && !error && data && !data.novel) {
    router.replace("/novels");
    return null;
  }

  // Loading
  if (loading) {
    return <Skeleton />;
  }

  // Error
  if (error || !data) {
    return <ErrorState message={error ? "Failed to load novel" : "Novel not found"} />;
  }

  const novel = data.novel;

  const tabs: { key: Tab; label: string; count?: number }[] = [
    { key: "characters", label: "Characters", count: novel.characters.length },
    { key: "chapters", label: "Chapters", count: novel.chapters.length },
    { key: "events", label: "Event Log" },
  ];

  return (
    <main className="min-h-screen bg-gray-50 dark:bg-gray-950">
      <div className="max-w-4xl mx-auto px-4 py-8">
        {/* --------------- Header --------------- */}
        <div className="mb-8">
          {/* Back link */}
          <Link
            href="/novels"
            className="inline-flex items-center gap-1 text-sm text-gray-500 dark:text-gray-400
                       hover:text-gray-700 dark:hover:text-gray-200 transition-colors mb-4"
          >
            <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 19l-7-7 7-7" />
            </svg>
            All Novels
          </Link>

          {/* Title row */}
          <div className="flex flex-wrap items-start justify-between gap-4 mb-3">
            <div>
              <h1 className="text-2xl font-bold text-gray-900 dark:text-gray-100 mb-2">
                {novel.title}
              </h1>
              <div className="flex flex-wrap items-center gap-2">
                <GenreBadge genre={novel.genre} />
                <StatusBadge status={novel.status} />
                <span className="text-sm text-gray-400 dark:text-gray-500">
                  &middot;
                </span>
                <span className="text-sm text-gray-500 dark:text-gray-400">
                  {novel.chapterCount} chapters
                </span>
              </div>
            </div>

            {/* Actions */}
            <NovelActions novel={novel} onRefresh={() => refetch()} />
          </div>

          {/* Updated timestamp */}
          <p className="text-xs text-gray-400 dark:text-gray-500">
            Last updated {new Date(novel.updatedAt).toLocaleString()}
          </p>
        </div>

        {/* --------------- Tab Bar --------------- */}
        <div className="flex border-b border-gray-200 dark:border-gray-800 mb-6">
          {tabs.map((tab) => (
            <button
              key={tab.key}
              type="button"
              onClick={() => setActiveTab(tab.key)}
              className={`relative px-4 py-3 text-sm font-medium transition-colors
                ${
                  activeTab === tab.key
                    ? "text-gray-900 dark:text-gray-100"
                    : "text-gray-500 dark:text-gray-400 hover:text-gray-700 dark:hover:text-gray-300"
                }`}
            >
              <span className="flex items-center gap-1.5">
                {tab.label}
                {tab.count !== undefined && (
                  <span
                    className={`px-1.5 py-0.5 rounded-md text-xs font-medium
                      ${
                        activeTab === tab.key
                          ? "bg-gray-200 dark:bg-gray-700"
                          : "bg-gray-100 dark:bg-gray-800"
                      }`}
                  >
                    {tab.count}
                  </span>
                )}
              </span>
              {/* Active indicator */}
              {activeTab === tab.key && (
                <span className="absolute bottom-0 left-0 right-0 h-0.5 bg-gray-900 dark:bg-gray-100 rounded-full" />
              )}
            </button>
          ))}
        </div>

        {/* --------------- Tab Content --------------- */}
        <div className="min-h-[300px]">
          {activeTab === "characters" && (
            <CharacterSection
              novelId={novel.id}
              characters={novel.characters}
              novelStatus={novel.status}
              onRefresh={() => refetch()}
            />
          )}

          {activeTab === "chapters" && (
            <ChapterSection
              novelId={novel.id}
              chapters={novel.chapters}
              characters={novel.characters}
              novelStatus={novel.status}
              onRefresh={() => refetch()}
            />
          )}

          {activeTab === "events" && (
            <EventLogTimeline aggregateId={novel.id} />
          )}
        </div>
      </div>
    </main>
  );
}
