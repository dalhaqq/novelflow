"use client";

import { useState, FormEvent } from "react";
import { useMutation } from "@apollo/client";
import { CREATE_NOVEL } from "@/graphql/mutations/novels";
import type { NovelDto, CreateNovelInput } from "@/lib/types";

interface CreateNovelFormProps {
  open: boolean;
  onClose: () => void;
  onCreated: (novel: NovelDto) => void;
}

export function CreateNovelForm({ open, onClose, onCreated }: CreateNovelFormProps) {
  const [title, setTitle] = useState("");
  const [genre, setGenre] = useState("");

  const [createNovel, { loading, error }] = useMutation<
    { createNovel: NovelDto },
    { input: CreateNovelInput }
  >(CREATE_NOVEL, {
    onCompleted(data) {
      onCreated(data.createNovel);
      setTitle("");
      setGenre("");
      onClose();
    },
  });

  if (!open) return null;

  function handleSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    createNovel({ variables: { input: { title, genre } } });
  }

  function handleBackdropClick(e: React.MouseEvent<HTMLDivElement>) {
    if (e.target === e.currentTarget) {
      onClose();
    }
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="create-novel-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 px-4"
      onClick={handleBackdropClick}
      onKeyDown={(e) => {
        if (e.key === "Escape") onClose();
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="create-novel-title"
        className="w-full max-w-md bg-white dark:bg-gray-900 rounded-xl shadow-2xl
                   border border-gray-200 dark:border-gray-800 p-8"
      >
        <h2 className="text-xl font-bold text-gray-900 dark:text-gray-100 mb-6 text-center">
          Create New Novel
        </h2>

        {error && (
          <div
            className="mb-4 p-3 rounded-lg text-sm
                       bg-red-50 text-red-700 dark:bg-red-900/30 dark:text-red-400
                       border border-red-200 dark:border-red-800"
          >
            {error.message}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-5">
          {/* Title */}
          <div>
            <label
              htmlFor="novel-title"
              className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1.5"
            >
              Title
            </label>
            <input
              id="novel-title"
              type="text"
              required
              placeholder="Enter novel title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                         bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                         placeholder:text-gray-400 dark:placeholder:text-gray-500
                         focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                         focus:border-transparent transition-shadow"
            />
          </div>

          {/* Genre */}
          <div>
            <label
              htmlFor="novel-genre"
              className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1.5"
            >
              Genre
            </label>
            <input
              id="novel-genre"
              type="text"
              required
              placeholder="e.g. Fantasy, Sci-Fi, Mystery"
              value={genre}
              onChange={(e) => setGenre(e.target.value)}
              className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                         bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                         placeholder:text-gray-400 dark:placeholder:text-gray-500
                         focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                         focus:border-transparent transition-shadow"
            />
          </div>

          {/* Actions */}
          <div className="flex gap-3 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="flex-1 py-2.5 px-4 rounded-lg font-medium text-sm
                         bg-gray-100 text-gray-700 dark:bg-gray-800 dark:text-gray-300
                         hover:bg-gray-200 dark:hover:bg-gray-700
                         focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                         transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={loading}
              className="flex-1 py-2.5 px-4 rounded-lg font-medium text-sm
                         bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                         hover:bg-gray-800 dark:hover:bg-gray-200
                         focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                         focus:ring-offset-2 dark:focus:ring-offset-gray-900
                         transition-colors
                         disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {loading ? "Creating..." : "Create"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
