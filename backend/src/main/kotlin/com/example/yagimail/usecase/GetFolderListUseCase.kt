package com.example.yagimail.usecase

import com.example.yagimail.domain.gateway.FolderGateway
import com.example.yagimail.domain.model.Folder
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetFolderListUseCase(
    private val mailboxResolver: MailboxResolver,
    private val folderGateway: FolderGateway,
) {
    fun execute(
        userId: UUID,
        mailboxId: UUID,
    ): List<Folder> = folderGateway.getFolderList(mailboxResolver.resolve(userId, mailboxId))
}
