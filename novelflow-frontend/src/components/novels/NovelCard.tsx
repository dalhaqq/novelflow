"use client";

import Link from "next/link";
import type { NovelDto, NovelStatus } from "@/lib/types";

const STATUS_STYLES: Record<NovelStatus, string> = {
  DRAFT:
    "bg-gray-100 text-gray-700 dark:bg-gray-800 dark:text-gray-300",
  PUBLISHED:
    "bg-green-100 text-green-700 dark:bg-green-900/30 dark:text-green-400",
  ARCHIVED:
    "bg-red-100 text-red-700 dark:bg-red-900/30 dark:text-red-400",
};

interface NovelCardProps {
  novel: NovelDto;
}

export function NovelCard({ novel }: NovelCardProps) {
  const statusStyle =
    STATUS_STYLES[novel.status] ?? STATUS_STYLES.DRAFT;

  return (
    <Link
      href={`/novels/${novel.id}`}
      className="block bg-white dark:bg-gray-900 rounded-xl shadow-lg
                 border border-gray-200 dark:border-gray-800 p-6
                 hover:shadow-xl hover:border-gray-300 dark:hover:border-gray-700
                 transition-all duration-200"
    >
      {/* Title */}
      <h3 className="text-lg font-semibold text-gray-900 dark:text-gray-100 truncate mb-3">
        {novel.title}
      </h3>

      {/* Badges row */}
      <div className="flex items-center gap-2 mb-3 flex-wrap">
        {/* Genre badge */}
        {novel.genre && (
          <span
            className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium
                       bg-indigo-50 text-indigo-700 dark:bg-indigo-900/30 dark:text-indigo-400
                       border border-indigo-200 dark:border-indigo-800"
          >
            {novel.genre}
          </span>
        )}

        {/* Status badge */}
        <span
          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${statusStyle}`}
        >
          {novel.status}
        </span>
      </div>

      {/* Chapter count */}
      <p className="text-sm text-gray-500 dark:text-gray-400">
        {novel.chapterCount} {novel.chapterCount === 1 ? "chapter" : "chapters"}
      </p>
    </Link>
  );
}
