"use client";

import { useState, type FormEvent } from "react";
import { useMutation } from "@apollo/client";
import type { CharacterDto } from "@/lib/types";
import { NovelStatus } from "@/lib/types";
import { ADD_CHARACTER, KILL_CHARACTER } from "@/graphql/mutations/characters";

interface CharacterSectionProps {
  novelId: string;
  characters: CharacterDto[];
  novelStatus?: NovelStatus;
  onRefresh: () => void;
}

export default function CharacterSection({ novelId, characters, novelStatus, onRefresh }: CharacterSectionProps) {
  const [showAddModal, setShowAddModal] = useState(false);
  const [killTarget, setKillTarget] = useState<CharacterDto | null>(null);

  const [addCharacter, { loading: adding }] = useMutation(ADD_CHARACTER);
  const [killCharacter, { loading: killing }] = useMutation(KILL_CHARACTER);
  const [mutationError, setMutationError] = useState<string | null>(null);

  // --------------- Add Character ---------------

  function handleAddSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = e.currentTarget;
    const name = (form.elements.namedItem("name") as HTMLInputElement).value.trim();
    const traitsRaw = (form.elements.namedItem("traits") as HTMLInputElement).value;
    const backstory = (form.elements.namedItem("backstory") as HTMLTextAreaElement).value.trim();
    const speechStyle = (form.elements.namedItem("speechStyle") as HTMLInputElement).value.trim();

    const traits = traitsRaw
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    addCharacter({
      variables: {
        input: {
          novelId,
          name,
          traits,
          ...(backstory ? { backstory } : {}),
          ...(speechStyle ? { speechStyle } : {}),
        },
      },
      onCompleted: () => {
        setShowAddModal(false);
        onRefresh();
      },
      onError: (err) => setMutationError(err.message),
    });
  }

  // --------------- Kill Character ---------------

  function handleKillConfirm(killedInChapterId?: string) {
    if (!killTarget) return;
    killCharacter({
      variables: {
        input: {
          novelId,
          characterId: killTarget.id,
          ...(killedInChapterId ? { killedInChapterId } : {}),
        },
      },
      onCompleted: () => {
        setKillTarget(null);
        onRefresh();
      },
      onError: (err) => setMutationError(err.message),
    });
  }

  // --------------- Helpers ---------------

  function getTraitsColor(trait: string): string {
    const hash = trait.split("").reduce((acc, c) => acc + c.charCodeAt(0), 0);
    const colors = [
      "bg-indigo-100 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-300",
      "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300",
      "bg-amber-100 text-amber-700 dark:bg-amber-900/40 dark:text-amber-300",
      "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300",
      "bg-cyan-100 text-cyan-700 dark:bg-cyan-900/40 dark:text-cyan-300",
      "bg-violet-100 text-violet-700 dark:bg-violet-900/40 dark:text-violet-300",
    ];
    return colors[hash % colors.length];
  }

  const aliveCount = characters.filter((c) => c.isAlive).length;
  const deadCount = characters.length - aliveCount;

  return (
    <div>
      {/* Header bar */}
      <div className="flex items-center justify-between mb-5">
        <div className="flex items-center gap-3">
          <h2 className="text-lg font-semibold text-gray-900 dark:text-gray-100">
            Characters
          </h2>
          <span className="text-sm text-gray-500 dark:text-gray-400">
            {characters.length} total ({aliveCount} alive, {deadCount} dead)
          </span>
        </div>
        {novelStatus !== NovelStatus.PUBLISHED &&
          novelStatus !== NovelStatus.ARCHIVED && (
        <button
          type="button"
          onClick={() => setShowAddModal(true)}
          className="px-4 py-2 rounded-lg font-medium text-sm
                     bg-gray-900 text-white dark:bg-gray-100 dark:text-gray-900
                     hover:bg-gray-800 dark:hover:bg-gray-200
                     focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500 focus:ring-offset-2
                     transition-colors"
        >
          + Add Character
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

      {/* Character list */}
      {characters.length === 0 ? (
        <div className="text-center py-12 text-gray-500 dark:text-gray-400">
          <p className="text-sm">No characters yet. Add your first character to get started.</p>
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2">
          {characters.map((char) => (
            <div
              key={char.id}
              className="bg-white dark:bg-gray-900 rounded-xl border border-gray-200 dark:border-gray-800 p-4
                         hover:shadow-md transition-shadow"
            >
              <div className="flex items-start justify-between gap-2 mb-2">
                <h3 className="font-semibold text-gray-900 dark:text-gray-100 truncate">
                  {char.name}
                </h3>
                {/* Alive / Dead badge */}
                <span
                  className={`shrink-0 px-2 py-0.5 rounded-full text-xs font-medium ${
                    char.isAlive
                      ? "bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300"
                      : "bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300"
                  }`}
                >
                  {char.isAlive ? "Alive" : "Dead"}
                </span>
              </div>

              {/* Traits */}
              {char.traits.length > 0 && (
                <div className="flex flex-wrap gap-1 mb-2">
                  {char.traits.map((trait) => (
                    <span
                      key={trait}
                      className={`px-2 py-0.5 rounded-md text-xs font-medium ${getTraitsColor(trait)}`}
                    >
                      {trait}
                    </span>
                  ))}
                </div>
              )}

              {/* Speech style */}
              {char.speechStyle && (
                <p className="text-xs text-gray-500 dark:text-gray-400 mb-2 italic">
                  Speech: {char.speechStyle}
                </p>
              )}

              {/* Backstory tooltip */}
              {char.backstory && (
                <details className="group mt-1">
                  <summary className="text-xs text-gray-400 dark:text-gray-500 cursor-pointer hover:text-gray-600 dark:hover:text-gray-300 transition-colors select-none">
                    Backstory
                  </summary>
                  <p className="mt-1 text-xs text-gray-600 dark:text-gray-400 leading-relaxed bg-gray-50 dark:bg-gray-800/50 rounded-lg p-2">
                    {char.backstory}
                  </p>
                </details>
              )}

              {/* Kill button */}
              {char.isAlive &&
                novelStatus !== NovelStatus.PUBLISHED &&
                novelStatus !== NovelStatus.ARCHIVED && (
                <button
                  type="button"
                  onClick={() => setKillTarget(char)}
                  className="mt-2 text-xs font-medium text-rose-600 dark:text-rose-400
                             hover:text-rose-800 dark:hover:text-rose-300
                             focus:outline-none underline underline-offset-2 transition-colors"
                >
                  Kill Character
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      {/* --------------- Add Character Modal --------------- */}
      {showAddModal && (
        <ModalOverlay onClose={() => setShowAddModal(false)}>
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="add-character-title"
            className="w-full max-w-md bg-white dark:bg-gray-900 rounded-xl shadow-2xl
                       border border-gray-200 dark:border-gray-800 p-6"
          >
            <h2 id="add-character-title" className="text-lg font-semibold text-gray-900 dark:text-gray-100 mb-5">
              Add Character
            </h2>
            <form onSubmit={handleAddSubmit} className="space-y-4">
              {/* Name */}
              <div>
                <label htmlFor="char-name" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  Name <span className="text-rose-500">*</span>
                </label>
                <input
                  id="char-name"
                  name="name"
                  type="text"
                  required
                  placeholder="e.g. Viktor Crane"
                  className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                             bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                             placeholder:text-gray-400 dark:placeholder:text-gray-500
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             focus:border-transparent transition-shadow"
                />
              </div>

              {/* Traits */}
              <div>
                <label htmlFor="char-traits" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  Traits <span className="text-rose-500">*</span>
                </label>
                <input
                  id="char-traits"
                  name="traits"
                  type="text"
                  required
                  placeholder="brave, clever, reckless"
                  className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                             bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                             placeholder:text-gray-400 dark:placeholder:text-gray-500
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             focus:border-transparent transition-shadow"
                />
                <p className="mt-1 text-xs text-gray-400 dark:text-gray-500">
                  Comma-separated list of traits
                </p>
              </div>

              {/* Backstory */}
              <div>
                <label htmlFor="char-backstory" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  Backstory
                </label>
                <textarea
                  id="char-backstory"
                  name="backstory"
                  rows={3}
                  placeholder="A brief history of the character…"
                  className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                             bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                             placeholder:text-gray-400 dark:placeholder:text-gray-500
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             focus:border-transparent transition-shadow resize-none"
                />
              </div>

              {/* Speech Style */}
              <div>
                <label htmlFor="char-speech" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
                  Speech Style
                </label>
                <input
                  id="char-speech"
                  name="speechStyle"
                  type="text"
                  placeholder="e.g. formal, uses metaphors, speaks in riddles"
                  className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                             bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                             placeholder:text-gray-400 dark:placeholder:text-gray-500
                             focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                             focus:border-transparent transition-shadow"
                />
              </div>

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
                  {adding ? "Adding…" : "Add Character"}
                </button>
              </div>
            </form>
          </div>
        </ModalOverlay>
      )}

      {/* --------------- Kill Confirmation Modal --------------- */}
      {killTarget && (
        <ModalOverlay onClose={() => setKillTarget(null)}>
          <KillDialog
            character={killTarget}
            onConfirm={handleKillConfirm}
            onCancel={() => setKillTarget(null)}
            loading={killing}
          />
        </ModalOverlay>
      )}
    </div>
  );
}

// --------------- Modal Overlay ---------------

function ModalOverlay({ children, onClose }: { children: React.ReactNode; onClose: () => void }) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <button
        type="button"
        aria-label="Close dialog"
        className="absolute inset-0 bg-black/50 border-0 cursor-default"
        onClick={onClose}
      />
      <div className="relative z-10">{children}</div>
    </div>
  );
}

// --------------- Kill Dialog ---------------

function KillDialog({
  character,
  onConfirm,
  onCancel,
  loading,
}: {
  character: CharacterDto;
  onConfirm: (chapterId?: string) => void;
  onCancel: () => void;
  loading: boolean;
}) {
  const [chapterId, setChapterId] = useState("");

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="kill-character-title"
      className="w-full max-w-sm bg-white dark:bg-gray-900 rounded-xl shadow-2xl
                 border border-gray-200 dark:border-gray-800 p-6"
    >
      <h3 id="kill-character-title" className="text-lg font-semibold text-gray-900 dark:text-gray-100 mb-2">
        Kill Character
      </h3>
      <p className="text-sm text-gray-600 dark:text-gray-400 mb-4">
        Are you sure you want to kill <strong>{character.name}</strong>? This cannot be undone.
      </p>

      {/* Optional chapter */}
      <div className="mb-5">
        <label htmlFor="kill-chapter-id" className="block text-sm font-medium text-gray-700 dark:text-gray-300 mb-1">
          Killed in Chapter ID (optional)
        </label>
        <input
          id="kill-chapter-id"
          type="text"
          value={chapterId}
          onChange={(e) => setChapterId(e.target.value)}
          placeholder="Leave blank if not in a specific chapter"
          className="w-full px-4 py-2.5 rounded-lg border border-gray-300 dark:border-gray-600
                     bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100
                     placeholder:text-gray-400 dark:placeholder:text-gray-500
                     focus:outline-none focus:ring-2 focus:ring-gray-400 dark:focus:ring-gray-500
                     focus:border-transparent transition-shadow"
        />
      </div>

      <div className="flex gap-3 justify-end">
        <button
          type="button"
          onClick={onCancel}
          disabled={loading}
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
          onClick={() => onConfirm(chapterId || undefined)}
          disabled={loading}
          className="px-4 py-2 rounded-lg font-medium text-sm
                     bg-rose-600 text-white
                     hover:bg-rose-700
                     focus:outline-none focus:ring-2 focus:ring-rose-400 focus:ring-offset-2
                     disabled:opacity-50 disabled:cursor-not-allowed
                     transition-colors"
        >
          {loading ? "Killing…" : "Confirm Kill"}
        </button>
      </div>
    </div>
  );
}
