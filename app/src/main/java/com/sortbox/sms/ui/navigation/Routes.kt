package com.sortbox.sms.ui.navigation

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val THREAD = "thread/{threadId}"
    const val COMPOSE = "compose?address={address}&body={body}"
    const val SEARCH = "search"
    const val FINANCE = "finance"
    const val STARRED = "starred"
    const val ARCHIVED = "archived"
    const val BLOCKED = "blocked"
    const val OFFERS = "offers"
    const val SETTINGS = "settings"
    const val AUTO_DELETE = "auto_delete"
    const val BACKUP = "backup"
    const val PRIVACY = "privacy"
    const val RULES = "rules"

    fun thread(threadId: Long) = "thread/$threadId"
    fun compose(address: String = "", body: String = ""): String {
        val encAddr = android.net.Uri.encode(address)
        val encBody = android.net.Uri.encode(body)
        return "compose?address=$encAddr&body=$encBody"
    }
}
