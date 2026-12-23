package com.example.cinevault.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MarqueeGold

enum class AppLanguage(val code: String, val nativeName: String, val englishLabel: String, val shortBadge: String) {
    ENGLISH("en", "English", "English", "EN"),
    BENGALI("bn", "বাংলা", "Bengali", "বাং"),
    HINDI("hi", "हिन्दी", "Hindi", "हि");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

object AppLanguagePrefs {
    private const val PREFS_NAME = "cinevault_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))
    }

    fun save(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .apply()
    }
}

data class AppStrings(
    val navHome: String,
    val navSearch: String,
    val navLibrary: String,
    val navAdmin: String,
    val languageTitle: String,
    val languageSubtitle: String,
    val changeLanguage: String,
    val close: String,
    val sectionContinueWatching: String,
    val sectionRecommended: String,
    val adFreeTitle: String,
    val legalNotice: String,
    val searchTitle: String,
    val searchPlaceholder: String,
    val libraryTitle: String,
    val libraryWatchlist: String,
    val libraryFavorites: String,
    val libraryHistory: String,
    val offlineLibraryActive: String,
    val offlineLibraryDesc: String,
    val adminButton: String,
    val adminStudio: String,
    val signOut: String,
    val watchNow: String,
    val resume: String,
    val trailer: String,
    val watchlist: String,
    val saved: String,
    val streamingQuality: String,
    val currentPlayback: String,
    val autoAdaptive: String,
    val subtitlesTitle: String,
    val audioTrackTitle: String,
    val speedTitle: String,
    val audioLabel: String,
    val ccOn: String,
    val ccOff: String,
    val retryStream: String,
    val previewBadge: String,
    val mutePreview: String,
    val unmutePreview: String,
    val pausePreview: String,
    val playPreview: String,
    val shelfNames: Map<String, String>
) {
    fun shelfTitle(slug: String, fallback: String): String = shelfNames[slug] ?: fallback

    companion object {
        val english = AppStrings(
            navHome = "Home",
            navSearch = "Search",
            navLibrary = "Library",
            navAdmin = "Admin",
            languageTitle = "App Language",
            languageSubtitle = "Choose your preferred display language",
            changeLanguage = "Change",
            close = "Close",
            sectionContinueWatching = "Continue Watching",
            sectionRecommended = "Recommended For You",
            adFreeTitle = "100% Ad-Free • No Forced Sign-In",
            legalNotice = "All built-in movies stream legally from verified Public Domain and Creative Commons sources.",
            searchTitle = "Discover",
            searchPlaceholder = "Search movies, series, genres or languages…",
            libraryTitle = "My Library",
            libraryWatchlist = "Watchlist",
            libraryFavorites = "Favorites",
            libraryHistory = "History",
            offlineLibraryActive = "Offline Library Active",
            offlineLibraryDesc = "Watchlist, favorites, and resume history work instantly on device. Sign in optionally to sync across devices or manage the catalog.",
            adminButton = "Admin",
            adminStudio = "Admin Studio",
            signOut = "Sign Out",
            watchNow = "Watch Now",
            resume = "Resume",
            trailer = "Trailer",
            watchlist = "Watchlist",
            saved = "Saved",
            streamingQuality = "Streaming Quality",
            currentPlayback = "Current playback",
            autoAdaptive = "Auto (Adaptive)",
            subtitlesTitle = "Subtitles / CC",
            audioTrackTitle = "Audio Track",
            speedTitle = "Playback Speed",
            audioLabel = "Audio",
            ccOn = "CC On",
            ccOff = "CC Off",
            retryStream = "Retry Stream",
            previewBadge = "PREVIEW",
            mutePreview = "Mute trailer preview",
            unmutePreview = "Unmute trailer preview",
            pausePreview = "Pause trailer preview",
            playPreview = "Play trailer preview",
            shelfNames = mapOf(
                "trending" to "Trending Movies",
                "full_length" to "Full-Length Movies (2–3 Hr)",
                "latest" to "Open Cinema Originals",
                "classics" to "Classic Full-Length Films",
                "animation" to "Sci-Fi & Animation",
                "hollywood" to "Hollywood Classics",
                "web_series" to "Popular Web Series",
                "bollywood" to "Bollywood Movies",
                "south_indian" to "South Indian Movies",
                "bengali" to "Bengali Movies",
                "recommended" to "Recommended For You"
            )
        )

        val bengali = AppStrings(
            navHome = "হোম",
            navSearch = "খুঁজুন",
            navLibrary = "লাইব্রেরি",
            navAdmin = "অ্যাডমিন",
            languageTitle = "অ্যাপের ভাষা",
            languageSubtitle = "আপনার পছন্দের ভাষা নির্বাচন করুন",
            changeLanguage = "বদলান",
            close = "বন্ধ করুন",
            sectionContinueWatching = "দেখা চালিয়ে যান",
            sectionRecommended = "আপনার জন্য বাছাই",
            adFreeTitle = "১০০% বিজ্ঞাপনমুক্ত • বাধ্যতামূলক লগইন নেই",
            legalNotice = "সব বিল্ট-ইন মুভি বৈধ পাবলিক ডোমেইন ও ক্রিয়েটিভ কমন্স সোর্স থেকে স্ট্রিম হয়।",
            searchTitle = "মুভি খুঁজুন",
            searchPlaceholder = "মুভি, সিরিজ, জনরা বা ভাষা খুঁজুন…",
            libraryTitle = "আমার লাইব্রেরি",
            libraryWatchlist = "ওয়াচলিস্ট",
            libraryFavorites = "পছন্দের",
            libraryHistory = "হিস্ট্রি",
            offlineLibraryActive = "অফলাইন লাইব্রেরি চালু আছে",
            offlineLibraryDesc = "ওয়াচলিস্ট, ফেভারিট ও রিজিউম হিস্ট্রি ফোনেই কাজ করে। ক্লাউড সিঙ্ক বা ক্যাটালগ ম্যানেজ করতে চাইলে লগইন করুন।",
            adminButton = "অ্যাডমিন",
            adminStudio = "অ্যাডমিন স্টুডিও",
            signOut = "সাইন আউট",
            watchNow = "এখন দেখুন",
            resume = "চালিয়ে যান",
            trailer = "ট্রেলার",
            watchlist = "ওয়াচলিস্ট",
            saved = "সেভ করা",
            streamingQuality = "ভিডিও কোয়ালিটি",
            currentPlayback = "বর্তমান প্লেব্যাক",
            autoAdaptive = "অটো (অ্যাডাপ্টিভ)",
            subtitlesTitle = "সাবটাইটেল / CC",
            audioTrackTitle = "অডিও ট্র্যাক",
            speedTitle = "প্লেব্যাক স্পিড",
            audioLabel = "অডিও",
            ccOn = "CC চালু",
            ccOff = "CC বন্ধ",
            retryStream = "আবার চেষ্টা করুন",
            previewBadge = "প্রিভিউ",
            mutePreview = "ট্রেলার সাউন্ড বন্ধ করুন",
            unmutePreview = "ট্রেলার সাউন্ড চালু করুন",
            pausePreview = "প্রিভিউ বিরতি দিন",
            playPreview = "প্রিভিউ চালান",
            shelfNames = mapOf(
                "trending" to "ট্রেন্ডিং মুভি",
                "full_length" to "সম্পূর্ণ মুভি (২–৩ ঘণ্টা)",
                "latest" to "ওপেন সিনেমা অরিজিনাল",
                "classics" to "ক্লাসিক সম্পূর্ণ মুভি",
                "animation" to "সাই-ফাই ও অ্যানিমেশন",
                "hollywood" to "হলিউড ক্লাসিক",
                "web_series" to "জনপ্রিয় ওয়েব সিরিজ",
                "bollywood" to "বলিউড মুভি",
                "south_indian" to "সাউথ ইন্ডিয়ান মুভি",
                "bengali" to "বাংলা মুভি",
                "recommended" to "আপনার জন্য বাছাই"
            )
        )

        val hindi = AppStrings(
            navHome = "होम",
            navSearch = "खोजें",
            navLibrary = "लाइब्रेरी",
            navAdmin = "एडमिन",
            languageTitle = "ऐप की भाषा",
            languageSubtitle = "अपनी पसंदीदा भाषा चुनें",
            changeLanguage = "बदलें",
            close = "बंद करें",
            sectionContinueWatching = "देखना जारी रखें",
            sectionRecommended = "आपके लिए सुझाव",
            adFreeTitle = "100% विज्ञापन-मुक्त • बिना लॉगिन के देखें",
            legalNotice = "सभी इनबिल्ट फिल्में वैध पब्लिक डोमेन और क्रिएटिव कॉमन्स स्रोतों से स्ट्रीम होती हैं।",
            searchTitle = "खोजें",
            searchPlaceholder = "फिल्म, सीरीज, श्रेणी या भाषा खोजें…",
            libraryTitle = "मेरी लाइब्रेरी",
            libraryWatchlist = "वॉचलिस्ट",
            libraryFavorites = "पसंदीदा",
            libraryHistory = "इतिहास",
            offlineLibraryActive = "ऑफ़लाइन लाइब्रेरी चालू है",
            offlineLibraryDesc = "वॉचलिस्ट, पसंदीदा और वॉच हिस्ट्री सीधे डिवाइस पर काम करते हैं। क्लाउड सिंक के लिए चाहें तो साइन इन करें।",
            adminButton = "एडमिन",
            adminStudio = "एडमिन स्टूडियो",
            signOut = "साइन आउट",
            watchNow = "अभी देखें",
            resume = "जारी रखें",
            trailer = "ट्रेलर",
            watchlist = "वॉचलिस्ट",
            saved = "सेव किया",
            streamingQuality = "वीडियो क्वालिटी",
            currentPlayback = "वर्तमान प्लेबैक",
            autoAdaptive = "ऑटो (एडैप्टिव)",
            subtitlesTitle = "सबटाइटल / CC",
            audioTrackTitle = "ऑडियो ट्रैक",
            speedTitle = "प्लेबैक स्पीड",
            audioLabel = "ऑडियो",
            ccOn = "CC चालू",
            ccOff = "CC बंद",
            retryStream = "फिर से चलाएं",
            previewBadge = "प्रीव्यू",
            mutePreview = "ट्रेलर आवाज़ बंद करें",
            unmutePreview = "ट्रेलर आवाज़ चालू करें",
            pausePreview = "प्रीव्यू रोकें",
            playPreview = "प्रीव्यू चलाएं",
            shelfNames = mapOf(
                "trending" to "ट्रेंडिंग फिल्में",
                "full_length" to "पूरी फिल्में (2–3 घंटे)",
                "latest" to "ओपन सिनेमा ओरिजिनल",
                "classics" to "क्लासिक पूरी फिल्में",
                "animation" to "साइ-फाइ और एनीमेशन",
                "hollywood" to "हॉलीवुड क्लासिक्स",
                "web_series" to "लोकप्रिय वेब सीरीज",
                "bollywood" to "बॉलीवुड फिल्में",
                "south_indian" to "साउथ इंडियन फिल्में",
                "bengali" to "बंगाली फिल्में",
                "recommended" to "आपके लिए सुझाव"
            )
        )

        fun forLanguage(language: AppLanguage): AppStrings = when (language) {
            AppLanguage.ENGLISH -> english
            AppLanguage.BENGALI -> bengali
            AppLanguage.HINDI -> hindi
        }
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalAppStrings = staticCompositionLocalOf { AppStrings.english }

@Composable
fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedSlate,
        icon = {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = MarqueeGold
            )
        },
        title = {
            Text(
                text = strings.languageTitle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.languageSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == currentLanguage
                    Surface(
                        color = if (selected) CinemaCrimson.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) CinemaCrimson else GlassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectLanguage(lang)
                                onDismiss()
                            }
                            .testTag("language_option_${lang.code}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lang.englishLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = CinemaCrimson,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(strings.close, color = MarqueeGold)
            }
        }
    )
}
