package com.example.yagimail.controller

import java.security.Principal
import java.util.UUID

/** JwtCookieFilter が principal の name に設定したユーザー ID を取り出す。 */
fun Principal.userId(): UUID = UUID.fromString(name)
