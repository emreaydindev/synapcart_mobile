package com.neilb.synapcart.data.repository

import com.neilb.synapcart.data.model.AnswerReportRequest
import com.neilb.synapcart.data.model.ChatMessageResponse
import com.neilb.synapcart.data.model.CompareProduct
import com.neilb.synapcart.data.model.CompareRequest
import com.neilb.synapcart.data.model.CompareResponse
import com.neilb.synapcart.data.model.ProductDTO
import com.neilb.synapcart.data.model.SessionResponse
import com.neilb.synapcart.data.model.SessionUpdateRequest
import com.neilb.synapcart.data.remote.SynapCartApi
import com.neilb.synapcart.data.remote.safeApiCall
import com.neilb.synapcart.domain.model.ChatMessage
import com.neilb.synapcart.domain.repository.SynapCartRepository
import com.neilb.synapcart.util.currentTimeMillis
import com.neilb.synapcart.util.parseServerTimestamp

class SynapCartRepositoryImpl(
    private val apiService: SynapCartApi
) : SynapCartRepository {

    override suspend fun getSessions(): Result<List<SessionResponse>> = safeApiCall {
        apiService.getSessions()
    }

    override suspend fun createSession(): Result<SessionResponse> = safeApiCall {
        apiService.createSession()
    }

    override suspend fun renameSession(sessionId: Int, title: String): Result<SessionResponse> = safeApiCall {
        apiService.renameSession(sessionId, SessionUpdateRequest(title.trim()))
    }

    override suspend fun deleteSession(sessionId: Int): Result<Unit> = safeApiCall {
        apiService.deleteSession(sessionId)
    }

    override suspend fun getMessages(sessionId: Int): Result<List<ChatMessage>> = safeApiCall {
        apiService.getMessages(sessionId).map { it.toDomain() }
    }

    override suspend fun compareProducts(products: List<ProductDTO>): Result<CompareResponse> = safeApiCall {
        apiService.compareProducts(
            CompareRequest(
                products.map {
                    CompareProduct(
                        title = it.title?.takeIf { t -> t.isNotBlank() } ?: it.link.orEmpty(),
                        price = it.price,
                        source = it.source,
                        link = it.link,
                        thumbnail = it.thumbnail
                    )
                }
            )
        )
    }

    override suspend fun reportAnswer(source: String, reason: String, comment: String?, answer: String): Result<Unit> = safeApiCall {
        apiService.reportAnswer(
            AnswerReportRequest(
                source = source,
                reason = reason,
                comment = comment?.trim()?.take(AnswerReportRequest.MAX_COMMENT)?.takeIf { it.isNotEmpty() },
                answer = answer.take(AnswerReportRequest.MAX_ANSWER)
            )
        )
    }

    private fun ChatMessageResponse.toDomain() = ChatMessage(
        id = id.toString(),
        text = content.orEmpty(),
        isUser = role != "assistant",
        timestamp = parseServerTimestamp(createdAt) ?: currentTimeMillis(),
        products = products.orEmpty()
    )
}
