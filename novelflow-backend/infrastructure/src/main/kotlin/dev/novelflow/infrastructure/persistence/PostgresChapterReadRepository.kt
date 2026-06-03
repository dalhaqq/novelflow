package dev.novelflow.infrastructure.persistence

import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.readmodel.ChapterReadModel
import dev.novelflow.infrastructure.persistence.tables.ChapterViewTable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import javax.sql.DataSource

/**
 * Read-side repository for chapter projections backed by Exposed and PostgreSQL.
 *
 * Queries the denormalized [ChapterViewTable] which is populated by the event
 * projector (see projector package).
 *
 * @param dataSource JDBC DataSource for the read-model database.
 */
class PostgresChapterReadRepository(
    private val dataSource: DataSource
) : ChapterReadRepository {

    private val db by lazy { Database.connect(dataSource) }

    override fun findById(chapterId: String): ChapterReadModel? {
        return transaction(db) {
            ChapterViewTable.selectAll()
                .where { ChapterViewTable.id eq UUID.fromString(chapterId) }
                .singleOrNull()
                ?.toChapterReadModel()
        }
    }

    override fun findByNovelId(novelId: String): List<ChapterReadModel> {
        return transaction(db) {
            ChapterViewTable.selectAll()
                .where { ChapterViewTable.novelId eq UUID.fromString(novelId) }
                .orderBy(ChapterViewTable.orderIndex, SortOrder.ASC)
                .map { it.toChapterReadModel() }
        }
    }

    // ---- ResultRow → ReadModel mapper ----

    private fun ResultRow.toChapterReadModel(): ChapterReadModel = ChapterReadModel(
        id = this[ChapterViewTable.id].toString(),
        novelId = this[ChapterViewTable.novelId].toString(),
        orderIndex = this[ChapterViewTable.orderIndex],
        title = this[ChapterViewTable.title],
        content = this[ChapterViewTable.content],
        status = this[ChapterViewTable.status],
        summary = this[ChapterViewTable.summary],
        isSummarized = this[ChapterViewTable.isSummarized],
        plot = this[ChapterViewTable.plot],
        createdAt = this[ChapterViewTable.createdAt].toInstant(ZoneOffset.UTC),
        updatedAt = this[ChapterViewTable.updatedAt].toInstant(ZoneOffset.UTC),
    )
}
