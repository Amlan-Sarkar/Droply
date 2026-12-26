package com.droply.app.engine

import java.util.Locale

data class ClassifiedEngineError(
    val source: String,
    val code: String,
    val friendly: String,
    val suggestion: String,
    val technical: String
)

object EngineErrorClassifier {

    fun classify(rawMessage: String?): ClassifiedEngineError {
        val technical = (rawMessage ?: "Unknown engine error").trim().ifBlank { "Unknown engine error" }
        val lower = technical.lowercase(Locale.US)

        return when {
            lower.contains("sign in to confirm your age") ||
                lower.contains("age-restricted") ||
                lower.contains("inappropriate for some users") -> ClassifiedEngineError(
                source = "Platform Auth",
                code = "AGE_RESTRICTED",
                friendly = "This media is age-restricted and requires signed-in cookies.",
                suggestion = "Import a cookies.txt file from Settings to verify your account.",
                technical = technical
            )

            lower.contains("confirm you're not a bot") ||
                lower.contains("sign in to confirm you're not a bot") ||
                (lower.contains("bot") && lower.contains("sign in")) -> ClassifiedEngineError(
                source = "Platform Auth",
                code = "BOT_CHECK",
                friendly = "Platform requested human verification or sign-in.",
                suggestion = "Import a Netscape cookies.txt file from your logged-in browser in Settings.",
                technical = technical
            )

            lower.contains("http error 403") ||
                lower.contains("signature extraction failed") ||
                lower.contains("n challenge solving failed") ||
                lower.contains("unable to extract") -> ClassifiedEngineError(
                source = "Extractor",
                code = "ENGINE_OUTDATED",
                friendly = "Site extractor blocked or outdated (HTTP 403 / signature error).",
                suggestion = "Update the embedded yt-dlp engine core (or switch to Nightly) and retry.",
                technical = technical
            )

            lower.contains("private video") ||
                lower.contains("video unavailable") ||
                lower.contains("this video is unavailable") ||
                lower.contains("members-only") -> ClassifiedEngineError(
                source = "Source Media",
                code = "UNAVAILABLE",
                friendly = "Media is private, members-only, or unavailable.",
                suggestion = "Verify the URL in your browser or import cookies.txt if you have access.",
                technical = technical
            )

            lower.contains("unsupported url") -> ClassifiedEngineError(
                source = "Input",
                code = "UNSUPPORTED_URL",
                friendly = "This URL format is not supported.",
                suggestion = "Paste the direct video or playlist page link instead of an embedded share page.",
                technical = technical
            )

            lower.contains("timed out") ||
                lower.contains("unable to resolve") ||
                lower.contains("failed to connect") ||
                lower.contains("network") -> ClassifiedEngineError(
                source = "Network",
                code = "NETWORK_ERROR",
                friendly = "Network timeout while reaching the media server.",
                suggestion = "Check your Wi-Fi or mobile data connection and try again.",
                technical = technical
            )

            else -> ClassifiedEngineError(
                source = "Engine",
                code = "EXTRACTION_FAILED",
                friendly = "Unable to analyze or download media from this URL.",
                suggestion = "Try updating the yt-dlp core engine or checking if cookies are needed.",
                technical = technical
            )
        }
    }
}
