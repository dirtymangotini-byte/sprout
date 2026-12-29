package com.dirtymangotini.babybook.core.model

object CopyRules {
    /**
     * App copy must not judge a child or claim a status. Screening result words that a
     * parent enters are data, not app-generated verdicts.
     */
    val bannedAppClaims: List<String> = listOf(
        "healthy",
        "up to date",
        "fully vaccinated",
        "fully immunised",
        "abnormal",
    )

    fun findBannedClaims(text: String): List<String> {
        val lower = text.lowercase()
        return bannedAppClaims.filter { lower.contains(it) }
    }
}
