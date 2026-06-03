package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table

/**
 * Exposed table object mapping to the `scene_character_view` join table.
 *
 * Maps characters to chapters with flashback metadata.
 * Composite primary key on (chapter_id, character_id).
 *
 * Schema:
 *   chapter_id    UUID NOT NULL REFERENCES chapter_view(id)
 *   character_id  UUID NOT NULL REFERENCES character_view(id)
 *   is_flashback  BOOLEAN DEFAULT false
 *   PRIMARY KEY (chapter_id, character_id)
 */
object SceneCharacterViewTable : Table("scene_character_view") {
    val chapterId = uuid("chapter_id")
    val characterId = uuid("character_id")
    val isFlashback = bool("is_flashback").default(false)

    override val primaryKey = PrimaryKey(chapterId, characterId)
}
