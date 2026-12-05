package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.MailConnectionVerifier
import com.example.yagimail.domain.gateway.MailboxRepository
import com.example.yagimail.domain.gateway.UserRepository
import com.example.yagimail.domain.model.GoogleIdentity
import com.example.yagimail.domain.model.SignupNotAllowedException
import com.example.yagimail.domain.model.User
import com.example.yagimail.domain.model.UserAlreadyExistsException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/** ユーザーと最初のメールボックスを登録する。 */
@Service
class SignUpUseCase(
    private val userRepository: UserRepository,
    private val mailboxRepository: MailboxRepository,
    private val mailConnectionVerifier: MailConnectionVerifier,
    private val signupPolicy: SignupPolicy,
    private val transactionTemplate: TransactionTemplate,
) {
    fun execute(
        identity: GoogleIdentity,
        input: MailboxInput,
    ): User {
        if (!signupPolicy.isAllowed(identity.email)) throw SignupNotAllowedException()
        if (userRepository.findByGoogleSub(identity.sub) != null) throw UserAlreadyExistsException()

        val user = User(id = UUID.randomUUID(), googleSub = identity.sub, email = identity.email, name = identity.name)
        val mailbox = input.toMailbox(id = UUID.randomUUID(), userId = user.id, current = null)

        // 接続確認は時間がかかるため、DB のトランザクションの外で行う
        mailConnectionVerifier.verify(mailbox)

        transactionTemplate.executeWithoutResult {
            userRepository.create(user)
            mailboxRepository.create(mailbox)
        }
        return user
    }
}
