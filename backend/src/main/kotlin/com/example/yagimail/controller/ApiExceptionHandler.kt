package com.example.yagimail.controller

import com.example.yagimail.domain.model.InvalidRequestException
import com.example.yagimail.domain.model.MailConnectionException
import com.example.yagimail.domain.model.MailboxNotFoundException
import com.example.yagimail.domain.model.SignupNotAllowedException
import com.example.yagimail.domain.model.UserAlreadyExistsException
import com.fasterxml.jackson.annotation.JsonInclude
import jakarta.mail.MessagingException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ErrorResponse(
    val error: String,
    val message: String? = null,
    /** メールサーバーの接続エラー時: imap / smtp */
    val target: String? = null,
    /** メールサーバーの接続エラー時: auth / connect / tls / host_not_allowed / folder_not_found */
    val reason: String? = null,
    /** 問題のあったホスト名やフォルダー名 */
    val detail: String? = null,
)

@RestControllerAdvice
class ApiExceptionHandler {
    private val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java)

    @ExceptionHandler(MailboxNotFoundException::class)
    fun handleMailboxNotFound(): ResponseEntity<ErrorResponse> = error(HttpStatus.NOT_FOUND, ErrorResponse("mailbox_not_found"))

    @ExceptionHandler(InvalidRequestException::class)
    fun handleInvalidRequest(e: InvalidRequestException): ResponseEntity<ErrorResponse> =
        error(HttpStatus.BAD_REQUEST, ErrorResponse("invalid_request", message = e.message))

    @ExceptionHandler(UserAlreadyExistsException::class)
    fun handleUserAlreadyExists(): ResponseEntity<ErrorResponse> = error(HttpStatus.CONFLICT, ErrorResponse("user_already_exists"))

    @ExceptionHandler(SignupNotAllowedException::class)
    fun handleSignupNotAllowed(): ResponseEntity<ErrorResponse> = error(HttpStatus.FORBIDDEN, ErrorResponse("signup_not_allowed"))

    /** メールボックスの設定でメールサーバーに接続できない。ユーザーが設定を直せば解消する */
    @ExceptionHandler(MailConnectionException::class)
    fun handleMailConnection(e: MailConnectionException): ResponseEntity<ErrorResponse> =
        error(
            HttpStatus.UNPROCESSABLE_CONTENT,
            ErrorResponse(
                error = "mail_connection_failed",
                target = e.target.name.lowercase(),
                reason = e.reason.name.lowercase(),
                detail = e.detail,
            ),
        )

    /** 接続後の IMAP / SMTP 操作の失敗 */
    @ExceptionHandler(MessagingException::class)
    fun handleMessaging(e: MessagingException): ResponseEntity<ErrorResponse> {
        logger.error("メールサーバーとの通信でエラーが発生しました: ${e.message}", e)
        return error(HttpStatus.BAD_GATEWAY, ErrorResponse("mail_server_error"))
    }

    private fun error(
        status: HttpStatus,
        body: ErrorResponse,
    ) = ResponseEntity.status(status).body(body)
}
