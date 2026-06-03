"use client";

import { useState, useEffect, type FormEvent } from "react";
import { useMutation } from "@apollo/client";
import Link from "next/link";
import { ChapterStatus, NovelStatus, type ChapterDto, type CharacterDto } from "@/lib/types";
import { ADD_CHAPTER, GENERATE_CHAPTER } from "@/graphql/mutations/chapters";

interface ChapterSectionProps {
  novelId: string;
  chapters: ChapterDto[];
  characters?: CharacterDto[];
  novelStatus?: NovelStatus;
  onRefresh: () => void;
}

export default function ChapterSection({ novelId, chapters, characters, novelStatus, onRefresh }: ChapterSectionProps) {
  const [showAddModal, setShowAddModal] = useState(false);
  const [selectedCharIds, setSelectedCharIds] = useState<Set<string>>(new Set());
  const [plot, setPlot] = useState("");
  const [suggestingPlot, setSuggestingPlot] = useState(false);

  const [addChapter, { loading: adding }] = useMutation(ADD_CHAPTER);
  const [generateChapter, { loading: isGenerating }] = useMutation(GENERATE_CHAPTER);
  const [generatingChapterId, setGeneratingChapterId] = useState<string | null>(null);
  const [mutationError, setMutationError] = useState<string | null>(null);

  // Reset character selection and plot when modal closes
  useEffect(() => {
    if (!showAddModal) {
      setSelectedCharIds(new Set());
      setPlot("");
    }
  }, [showAddModal]);

  const sorted = [...chapters].sort((a, b) => a.orderIndex - b.orderIndex);
  const nextOrderIndex = sorted.length > 0 ? sorted[sorted.length - 1].orderIndex + 1 : 1;

  // --------------- Suggest Plot ---------------

  async function handleSuggestPlot() {
    setSuggestingPlot(true);
    try {
      const token = localStorage.getItem("token");
      const titleInput = document.getElementById("chapter-title") as HTMLInputElement;
      const chapterTitle = titleInput?.value?.trim() || "";
      const res = await fetch(
        `http://localhost:8080/api/v1/novels/${novelId}/suggest-plot?token=${token}`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            title: chapterTitle,
            selectedCharacterIds: Array.from(selectedCharIds),
          }),
        },
      );
      if (!res.ok) throw new Error(await res.text());
      const data = await res.json();
      setPlot(data.plot);
    } catch (err: unknown) {
      setMutationError(err instanceof Error ? err.message : "Failed to suggest plot");
    } finally {
      setSuggestingPlot(false);
    }
  }

  // --------------- Add Chapter ---------------

  function handleAddSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget;
    const title = (form.elements.namedItem("title") as HTMLInputElement).value.trim();

    // Dead characters must go to flashbackCharacterIds per backend validation
    const charList = characters ?? [];
    const deadSet = new Set(charList.filter((c) => !c.isAlive).map((c) => c.id));
    const flashbackIds = Array.from(selectedCharIds).filter((id) => deadSet.has(id));
    const regularIds = Array.from(selectedCharIds).filter((id) => !deadSet.has(id));

    addChapter({
        variables: {
          input: {
            novelId,
            title: title,
            characterIds: Array.from(selectedCharIds).filter((id) => {
              const char = characters?.find((c) => c.id === id);
              return char?.isAlive !== false;
            }),
            flashbackCharacterIds: Array.from(selectedCharIds).filter((id) => {
              const char = characters?.find((c) => c.id === id);
              return char?.isAlive === false;
            }),
            plot: plot.trim() || null,
          },
        },
        onCompleted: () => {
        setShowAddModal(false);
        onRefresh();
      },
      onError: (err) => setMutationError(err.message),
    });
  }

  // --------------- Generate ---------------

  function handleGenerate(chapterId: string) {
    setGeneratingChapterId(chapterId);
    generateChapter({
      variables: { input: { novelId, chapterId } },
      onCompleted: () => {
        setGeneratingChapterId(null);
        onRefresh();
      },
      onError: (err) => {
        setGeneratingChapterId(null);
        setMutationError(err.message);
      },
    });
  }

  // --------------- Status badge ---------------

  function StatusBadge({ status }: { status: ChapterStatus }) {
    const config: Record<
      ChapterStatus,
      { label: string; classes: string; animated?: boolean }
    > = {
      [ChapterStatus.PENDING]: {
        label: "Pending",
        classes:
          "bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-400",
      },
      [ChapterStatus.GENERATING]: {
        label: "Generating",
        classes:
          "bg-yellow-100 text-yellow-700 dark:bg-yellow-900/40 dark:text-yellow-300 animate-pulse-glow",
        animated: true,
      },
      [ChapterStatus.COMPLETED]: {
        label: "Completed",
        classes:
          "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300",
      },
      [ChapterStatus.FAILED]: {
        label: "Failed",
        classes:
          "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300",
      },
    };

    const { label, classes } = config[status];
    return (
      <span className={`shrink-0 px-2 py-0.5 rounded-full text-xs font-medium ${classes}`}>
        {label}
      </span>
    );
  }

  // --------------- Content preview ---------------

  function ContentPreview({ content }: { content: string | null }) {
    if (!content) return null;
    const preview =
      content.length > 150 ? content.substring(0, 150) + "…" : content;
    return (
      <p className="mt-2 text-xs text-gray-500 dark:text-gray-400 leading-relaxed line-clamp-3">
        {preview}
      </p>
    );
  }

  return (
    <div>
      {/* Header bar */}
      <div className="flex items-center justify-between mb-5">
        <div className="flex items-center gap-3">
          <h2 className="text-lg font-semibold text-gray-900 dark:text-gray-100">
            Chapters
          </h2>
          <span className="text-sm text-gray-500 dark:text-gray-400">
            {chapters.length} total
          </span>
        </div>
        {novelStatus !== NovelStatus.PUBLISHED && novelStatus !== NovelStatus.ARCHIVED && (
        <button
          type="button"
          onClick={() => setShowAddModal(true)}
          className="px-4 py-2 rounded-lg font-medium text-sm
                     bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                     hover:bg-gray-800 dark:hover:bg-gray-200
                     focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                     transition-colors"
        >
          + Add Chapter
        </button>
        )}
      </div>

      {/* Error banner */}
      {mutationError && (
        <div className="mb-4 text-sm text-rose-600 dark:text-rose-400 bg-rose-50 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-800 rounded-lg px-3 py-2 flex items-center justify-between">
          <span>{mutationError}</span>
          <button type="button" onClick={() => setMutationError(null)} className="text-xs underline hover:no-underline ml-2">Dismiss</button>
        </div>
      )}

      {/* Chapter list */}
      {chapters.length === 0 ? (
        <div className="text-center py-12 text-gray-500 dark:text-gray-400">
          <p className="text-sm">No chapters yet. Add your first chapter to begin.</p>
        </div>
      ) : (
        <div className="space-y-3">
          {sorted.map((ch) => (
            <div
              key={ch.id}
              className="bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800 p-4
                         hover:shadow-md transition-shadow"
            >
              <div className="flex items-start justify-between gap-3">
                <Link
                  href={`/novels/${novelId}/chapters/${ch.id}`}
                  className="min-w-0 flex-1 group"
                >
                  <div className="flex items-center gap-2 mb-1">
                    <span className="text-xs font-mono text-gray-400 dark:text-gray-500 shrink-0">
                      #{ch.orderIndex}
                    </span>
                    <h3 className="font-semibold text-gray-900 dark:text-gray-100 truncate group-hover:text-gray-600 dark:group-hover:text-gray-300 transition-colors">
                      {ch.title}
                    </h3>
                  </div>
                  <ContentPreview content={ch.content} />
                  {ch.summary && (
                    <p className="mt-1 text-xs italic text-gray-400 dark:text-gray-500">
                      {ch.summary}
                    </p>
                  )}
                </Link>

                {/* Status + Actions */}
                <div className="flex flex-col items-end gap-2 shrink-0">
                  <StatusBadge status={ch.status} />

                  {/* Generate button — only for PENDING chapters */}
                  {ch.status === ChapterStatus.PENDING && (
                    <button
                      type="button"
                      onClick={() => handleGenerate(ch.id)}
                      disabled={generatingChapterId === ch.id}
                      className="px-3 py-1 rounded-md text-xs font-medium
                                 bg-indigo-100 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-300
                                 hover:bg-indigo-200 dark:hover:bg-indigo-900/60
                                 focus:outline-none focus:ring-2 focus:ring-indigo-400 focus:ring-offset-1
                                 disabled:opacity-50 disabled:cursor-not-allowed
                                 transition-colors"
                    >
                      {generatingChapterId === ch.id ? "Starting…" : "Generate"}
                    </button>
                  )}

                  {/* Retry button — for FAILED chapters */}
                  {ch.status === ChapterStatus.FAILED && (
                    <button
                      type="button"
                      onClick={() => handleGenerate(ch.id)}
                      disabled={generatingChapterId === ch.id}
                      className="px-3 py-1 rounded-md text-xs font-medium
                                 bg-amber-100 text-amber-700 dark:bg-amber-900/40 dark:text-amber-300
                                 hover:bg-amber-200 dark:hover:bg-amber-900/60
                                 focus:outline-none focus:ring-2 focus:ring-amber-400 focus:ring-offset-1
                                 disabled:opacity-50 disabled:cursor-not-allowed
                                 transition-colors"
                    >
                      {generatingChapterId === ch.id ? "Retrying…" : "Retry"}
                    </button>
                  )}
                </div>
              </div>

              {/* Timestamp */}
              <p className="mt-2 text-xs text-gray-400 dark:text-gray-500">
                Created {new Date(ch.createdAt).toLocaleDateString()}
              </p>
            </div>
          ))}
        </div>
      )}

      {/* --------------- Add Chapter Modal --------------- */}
      {showAddModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <button
            type="button"
            aria-label="Close dialog"
            className="absolute inset-0 bg-black/50 border-0 cursor-default"
            onClick={() => setShowAddModal(false)}
          />
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="add-chapter-title"
            className="relative z-10 w-full max-w-md bg-white dark:bg-gray-900 rounded-xl shadow-2xl
                       border border-gray-200 dark:border-gray-800 p-6"
          >
            <h2 id="add-chapter-title" className="text-lg font-semibold text-gray-900 dark:text-gray-100 mb-5">
              Add Chapter
            </h2>
            <form onSubmit={handleAddSubmit} className="space-y-4">
              {/* Title */}
              <div>
                <label htmlFor="chapter-title" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  Title <span className="text-rose-500">*</span>
                </label>
                <input
                  id="chapter-title"
                  name="title"
                  type="text"
                  required
                  placeholder="e.g. The Awakening"
                  className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                             bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                             placeholder:text-gray-400 dark:placeholder:text-gray-500
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             focus:border-transparent transition-shadow"
                />
              </div>

              {/* Character selection */}
              {characters && characters.length > 0 && (
                <div>
                  <p className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-2">
                    Characters in this Chapter
                  </p>
                  <div className="max-h-48 overflow-y-auto space-y-1 border border-gray-200 dark:border-gray-700 rounded-lg p-2">
                    {characters.map((char) => (
                      <label
                        key={char.id}
                        className="flex items-center gap-2 px-2 py-1.5 rounded-md hover:bg-gray-50 dark:hover:bg-gray-800 cursor-pointer transition-colors"
                      >
                        <input
                          type="checkbox"
                          checked={selectedCharIds.has(char.id)}
                          onChange={(e) => {
                            const next = new Set(selectedCharIds);
                            e.target.checked ? next.add(char.id) : next.delete(char.id);
                            setSelectedCharIds(next);
                          }}
                          className="rounded border-gray-300 dark:border-gray-600 text-gray-900 dark:text-gray-100 focus:ring-gray-500"
                        />
                        <span className="text-sm text-gray-900 dark:text-gray-100 truncate flex-1">
                          {char.name}
                        </span>
                        <span
                          className={`text-xs px-1.5 py-0.5 rounded-full font-medium ${
                            char.isAlive
                              ? "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300"
                              : "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300"
                          }`}
                        >
                          {char.isAlive ? "Alive" : "Dead"}
                        </span>
                      </label>
                    ))}
                  </div>
                  <p className="mt-1 text-xs text-gray-400 dark:text-gray-500">
                    Dead characters automatically appear as flashback.
                  </p>
                </div>
              )}

              {/* Plot */}
              <div>
                <label htmlFor="chapter-plot" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  Plot Plan
                </label>
                <textarea
                  id="chapter-plot"
                  name="plot"
                  rows={3}
                  placeholder="Optional: describe what should happen in this chapter..."
                  value={plot}
                  onChange={(e) => setPlot(e.target.value)}
                  className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                             bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                             placeholder:text-gray-400 dark:placeholder:text-gray-500
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             focus:border-transparent transition-shadow resize-y"
                />
                <button
                  type="button"
                  onClick={handleSuggestPlot}
                  disabled={suggestingPlot}
                  className="mt-2 px-3 py-1.5 rounded-lg text-xs font-medium
                             bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300
                             hover:bg-gray-200 dark:hover:bg-gray-700
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                             disabled:opacity-50 disabled:cursor-not-allowed
                             transition-colors"
                >
                  {suggestingPlot ? "Suggesting…" : "Suggest Plot"}
                </button>
              </div>

              {/* Order index (display only) */}
              <p className="text-xs text-gray-400 dark:text-gray-500">
                Order index: <span className="font-mono">{nextOrderIndex}</span> (auto-assigned)
              </p>

              {/* Actions */}
              <div className="flex gap-3 justify-end pt-2">
                <button
                  type="button"
                  onClick={() => setShowAddModal(false)}
                  className="px-4 py-2 rounded-lg font-medium text-sm
                             bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300
                             hover:bg-gray-200 dark:hover:bg-gray-700
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                             transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={adding}
                  className="px-4 py-2 rounded-lg font-medium text-sm
                             bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                             hover:bg-gray-800 dark:hover:bg-gray-200
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                             disabled:opacity-50 disabled:cursor-not-allowed
                             transition-colors"
                >
                  {adding ? "Adding…" : "Add Chapter"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
