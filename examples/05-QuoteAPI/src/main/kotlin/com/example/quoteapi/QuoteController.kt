package com.example.quoteapi

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.*
import java.net.URI
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@RestController
@RequestMapping("/api/v1/quotes")
class QuoteController {

    /** 인메모리 저장소 — 학습용 (DB 없이 라우팅·DTO·검증만 보여줌) */
    private val store = ConcurrentHashMap<UUID, Quote>()

    init {
        listOf(
            "탁월함은 행위가 아니라 습관이다." to "아리스토텔레스",
            "코드는 사람이 읽기 위해 작성된다." to "Donald Knuth",
            "Make it work, make it right, make it fast." to "Kent Beck",
        ).forEach { (text, author) ->
            val id = UUID.randomUUID()
            store[id] = Quote(id, text, author, Instant.now())
        }
    }

    @GetMapping
    fun list(): List<QuoteResponse> = store.values
        .sortedByDescending { it.createdAt }
        .map(QuoteResponse::from)

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID): QuoteResponse {
        val q = store[id] ?: throw QuoteNotFoundException(id)
        return QuoteResponse.from(q)
    }

    @PostMapping
    fun create(@Valid @RequestBody body: CreateQuoteRequest): ResponseEntity<QuoteResponse> {
        val id = UUID.randomUUID()
        val quote = Quote(id, body.text, body.author, Instant.now())
        store[id] = quote
        return ResponseEntity
            .created(URI.create("/api/v1/quotes/$id"))
            .body(QuoteResponse.from(quote))
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: UUID) {
        store.remove(id) ?: throw QuoteNotFoundException(id)
    }
}

data class Quote(
    val id: UUID,
    val text: String,
    val author: String,
    val createdAt: Instant,
)

data class CreateQuoteRequest(
    @field:NotBlank @field:Size(min = 1, max = 500)
    val text: String,

    @field:NotBlank @field:Size(min = 1, max = 100)
    val author: String,
)

data class QuoteResponse(
    val id: UUID,
    val text: String,
    val author: String,
    val createdAt: Instant,
) {
    companion object {
        fun from(q: Quote) = QuoteResponse(q.id, q.text, q.author, q.createdAt)
    }
}

class QuoteNotFoundException(val id: UUID) : RuntimeException("Quote not found: $id")

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(QuoteNotFoundException::class)
    fun notFound(ex: QuoteNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Quote ${ex.id} not found").apply {
            title = "Quote Not Found"
            setProperty("quoteId", ex.id)
        }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(ex: MethodArgumentNotValidException): ProblemDetail {
        val errors = ex.bindingResult.fieldErrors.map {
            mapOf("field" to it.field, "rejected" to it.rejectedValue, "reason" to it.defaultMessage)
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request").apply {
            title = "Validation Failed"
            setProperty("errors", errors)
        }
    }
}
