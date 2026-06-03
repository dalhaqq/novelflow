package dev.novelflow.domain.aggregate

import dev.novelflow.domain.event.ChapterCreated
import dev.novelflow.domain.event.ChapterEvent
import dev.novelflow.domain.event.ChapterGenerationCompleted
import dev.novelflow.domain.event.ChapterGenerationFailed
import dev.novelflow.domain.event.ChapterGenerationStarted
import dev.novelflow.domain.exception.ChapterException
import dev.novelflow.es.Aggregate

enum class ChapterStatus {
    PENDING,
    GENERATING,
    COMPLETED,
    FAILED,
}

class Chapter : Aggregate<ChapterEvent>() {
    override lateinit var id: String
    override val aggregateType: String get() = "Chapter"

    lateinit var novelId: String
        private set
    var orderIndex: Int = 0
        private set
    var status: ChapterStatus = ChapterStatus.PENDING
        private set
    var content: String? = null
        private set
    var failureReason: String? = null
        private set

    companion object {
        fun create(
            id: String,
            novelId: String,
            title: String,
            orderIndex: Int,
        ): Chapter {
            val chapter = Chapter()
            chapter.applyChange(
                ChapterCreated(
                    aggregateId = id,
                    version = 1,
                    novelId = novelId,
                    title = title,
                    orderIndex = orderIndex,
                ),
            )
            return chapter
        }
    }

    fun startGeneration() {
        if (status == ChapterStatus.GENERATING) {
            throw ChapterException("Chapter is already generating")
        }
        if (status == ChapterStatus.COMPLETED) {
            throw ChapterException("Chapter is already completed")
        }
        applyChange(
            ChapterGenerationStarted(
                aggregateId = id,
                version = version + 1,
            ),
        )
    }

    fun completeGeneration(content: String) {
        if (status != ChapterStatus.GENERATING) {
            throw ChapterException("Chapter must be in GENERATING status to complete")
        }
        applyChange(
            ChapterGenerationCompleted(
                aggregateId = id,
                version = version + 1,
                content = content,
            ),
        )
    }

    fun failGeneration(reason: String) {
        if (status != ChapterStatus.GENERATING) {
            throw ChapterException("Chapter must be in GENERATING status to fail")
        }
        applyChange(
            ChapterGenerationFailed(
                aggregateId = id,
                version = version + 1,
                reason = reason,
            ),
        )
    }

    override fun apply(event: ChapterEvent) {
        when (event) {
            is ChapterCreated -> {
                id = event.aggregateId
                novelId = event.novelId
                orderIndex = event.orderIndex
                status = ChapterStatus.PENDING
            }
            is ChapterGenerationStarted -> {
                status = ChapterStatus.GENERATING
            }
            is ChapterGenerationCompleted -> {
                status = ChapterStatus.COMPLETED
                content = event.content
            }
            is ChapterGenerationFailed -> {
                status = ChapterStatus.FAILED
                failureReason = event.reason
            }
            // ChapterContentStreamed is handled by the AI pipeline, not the aggregate
            else -> {}
        }
    }
}
