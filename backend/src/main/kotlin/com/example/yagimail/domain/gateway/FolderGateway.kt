package com.example.yagimail.domain.gateway

import com.example.yagimail.domain.model.Folder
import com.example.yagimail.domain.model.Mailbox

interface FolderGateway {
    fun getFolderList(mailbox: Mailbox): List<Folder>
}
