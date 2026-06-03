package dev.novelflow.infrastructure.persistence

import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.readmodel.CharacterReadModel
import dev.novelflow.application.readmodel.NovelReadModel

import dev.novelflow.application.readmodel.NovelSummaryReadModel
import dev.novelflow.infrastructure.persistence.tables.CharacterViewTable
import dev.novelflow.infrastructure.persistence.tables.NovelSummaryViewTable
import dev.novelflow.infrastructure.persistence.tables.NovelViewTable
import dev.novelflow.infrastructure.persistence.tables.SceneCharacterViewTable
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.JoinType
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

/**
 * Read-side repository for novel projections backed by Exposed and PostgreSQL.
 *
 * Queries the denormalized [NovelViewTable] and [CharacterViewTable] which are
 * populated by the event projector (see projector package).
 *
 * @param dataSource JDBC DataSource for the read-model database.
 */
class PostgresNovelReadRepository(
    private val dataSource: DataSource
) : NovelReadRepository {

    private val db by lazy { Database.connect(dataSource) }
    private val json = Json { ignoreUnknownKeys = true }

    override fun findById(novelId: String): NovelReadModel? {
        return transaction(db) {
            NovelViewTable.selectAll()
                .where { NovelViewTable.id eq UUID.fromString(novelId) }
                .singleOrNull()
                ?.toNovelReadModel()
        }
    }

    override fun findByAuthorId(
        authorId: String,
        limit: Int,
        after: String?
    ): Triple<List<NovelReadModel>, Boolean, Int> {
        return transaction(db) {
            val cond1 = NovelViewTable.authorId eq java.util.UUID.fromString(authorId)
            val fullCondition = if (after != null) {
                val afterLocal = Instant.parse(after).atZone(ZoneOffset.UTC).toLocalDateTime()
                val cond2 = NovelViewTable.createdAt less afterLocal
                cond1.and(cond2)
            } else {
                cond1
            }

            val rows = NovelViewTable.selectAll()
                .where(fullCondition)
                .orderBy(NovelViewTable.createdAt, SortOrder.DESC)
                .limit(limit + 1)
                .toList()

            val hasMore = rows.size > limit
            val items = rows.take(limit).map { it.toNovelReadModel() }
            val totalCount = NovelViewTable.selectAll()
                .where { NovelViewTable.authorId eq java.util.UUID.fromString(authorId) }
                .count()
                .toInt()
            Triple(items, hasMore, totalCount)
        }
    }

    override fun findCharactersByNovelId(novelId: String): List<CharacterReadModel> {
        return transaction(db) {
            CharacterViewTable.selectAll()
                .where { CharacterViewTable.novelId eq UUID.fromString(novelId) }
                .map { it.toCharacterReadModel() }
        }
    }

    override fun findCharactersByChapterId(chapterId: String): List<CharacterReadModel> {
        return transaction(db) {
            CharacterViewTable
                .join(
                    SceneCharacterViewTable,
                    JoinType.INNER,
                    CharacterViewTable.id,
                    SceneCharacterViewTable.characterId,
                )
                .selectAll()
                .where {
                    SceneCharacterViewTable.chapterId eq UUID.fromString(chapterId)
                }
                .map { it.toCharacterReadModel() }
        }
    }

    override fun findCharacterById(characterId: String): CharacterReadModel? {
        return transaction(db) {
            CharacterViewTable.selectAll()
                .where { CharacterViewTable.id eq UUID.fromString(characterId) }
                .singleOrNull()
                ?.toCharacterReadModel()
        }
    }

    override fun findSummariesByNovelId(novelId: String): List<NovelSummaryReadModel> {
        return transaction(db) {
            NovelSummaryViewTable.selectAll()
                .where { NovelSummaryViewTable.novelId eq UUID.fromString(novelId) }
                .orderBy(NovelSummaryViewTable.fromChapter, SortOrder.ASC)
                .map { it.toNovelSummaryReadModel() }
        }
    }

    override suspend fun saveSummary(summary: NovelSummaryReadModel) {
        transaction(db) {
            NovelSummaryViewTable.insert {
                it[id] = UUID.fromString(summary.id)
                it[novelId] = UUID.fromString(summary.novelId)
                it[fromChapter] = summary.fromChapter
                it[toChapter] = summary.toChapter
                it[summaryText] = summary.summaryText
                it[createdAt] = summary.createdAt.atZone(ZoneOffset.UTC).toLocalDateTime()
            }
        }
    }

    // ---- ResultRow → ReadModel mappers ----

    private fun ResultRow.toNovelReadModel(): NovelReadModel = NovelReadModel(
        id = this[NovelViewTable.id].toString(),
        title = this[NovelViewTable.title],
        genre = this[NovelViewTable.genre],
        authorId = this[NovelViewTable.authorId].toString(),
        status = this[NovelViewTable.status],
        chapterCount = this[NovelViewTable.chapterCount],
        createdAt = this[NovelViewTable.createdAt].toInstant(ZoneOffset.UTC),
        updatedAt = this[NovelViewTable.updatedAt].toInstant(ZoneOffset.UTC),
    )

    private fun ResultRow.toCharacterReadModel(): CharacterReadModel = CharacterReadModel(
        id = this[CharacterViewTable.id].toString(),
        novelId = this[CharacterViewTable.novelId].toString(),
        name = this[CharacterViewTable.name],
        traits = parseTraits(this[CharacterViewTable.traits]),
        backstory = this[CharacterViewTable.backstory],
        speechStyle = this[CharacterViewTable.speechStyle],
        isAlive = this[CharacterViewTable.isAlive],
    )

    /**
     * Parses a JSON array string (e.g. `["brave","loyal"]`) into a [List<String>].
     * Returns an empty list for blank or null values.
     */
    private fun parseTraits(traits: String): List<String> {
        if (traits.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<String>>(traits)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun ResultRow.toNovelSummaryReadModel(): NovelSummaryReadModel = NovelSummaryReadModel(
        id = this[NovelSummaryViewTable.id].toString(),
        novelId = this[NovelSummaryViewTable.novelId].toString(),
        fromChapter = this[NovelSummaryViewTable.fromChapter],
        toChapter = this[NovelSummaryViewTable.toChapter],
        summaryText = this[NovelSummaryViewTable.summaryText],
        createdAt = this[NovelSummaryViewTable.createdAt].toInstant(ZoneOffset.UTC),
    )
}
