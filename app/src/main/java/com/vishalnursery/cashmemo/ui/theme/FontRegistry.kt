package com.vishalnursery.cashmemo.ui.theme

import android.os.Build
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.model.AppearanceFonts
import java.io.File

data class FontDescriptor(
    val regularFile: File,
    val boldFile: File? = null,
    val isVariableWeight: Boolean = false,
    val regularStamp: Long = regularFile.lastModified()
)

object FontRegistry {

    private val poppinsFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.poppins_regular, FontWeight.Normal),
            Font(R.font.poppins_bold, FontWeight.Bold)
        )
    }

    private val hindFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.hind_regular, FontWeight.Normal),
            Font(R.font.hind_bold, FontWeight.Bold)
        )
    }

    private val martelSansFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.martel_sans_regular, FontWeight.Normal),
            Font(R.font.martel_sans_bold, FontWeight.Bold)
        )
    }

    private val vesperLibreFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.vesper_libre_regular, FontWeight.Normal),
            Font(R.font.vesper_libre_bold, FontWeight.Bold)
        )
    }

    private val yantramanavFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.yantramanav_regular, FontWeight.Normal),
            Font(R.font.yantramanav_bold, FontWeight.Bold)
        )
    }

    fun resolveFontFamily(fontId: String, activeDescriptor: FontDescriptor?): FontFamily? {
        return when (fontId) {
            AppearanceFonts.SYSTEM_DEFAULT_ID -> null
            AppearanceFonts.POPPINS_ID -> poppinsFamily
            AppearanceFonts.HIND_ID -> hindFamily
            AppearanceFonts.MARTEL_SANS_ID -> martelSansFamily
            AppearanceFonts.VESPER_LIBRE_ID -> vesperLibreFamily
            AppearanceFonts.YANTRA_MANAV_ID -> yantramanavFamily
            else -> buildFileFontFamily(activeDescriptor)
        }
    }

    fun previewFontFamily(fontId: String, descriptor: FontDescriptor?): FontFamily {
        return resolveFontFamily(fontId, descriptor) ?: FontFamily.Default
    }

    /**
     * Always keep tabular monospace numerals regardless of selected text font.
     */
    fun numeralFontFamily(): FontFamily = FontFamily.Monospace

    fun buildFileFontFamily(descriptor: FontDescriptor?): FontFamily? {
        val reg = descriptor?.regularFile?.takeIf { it.exists() && it.isFile } ?: return null
        val bold = descriptor.boldFile?.takeIf { it.exists() && it.isFile }
        return runCatching {
            if (bold != null) {
                FontFamily(
                    Font(file = reg, weight = FontWeight.Normal),
                    Font(file = bold, weight = FontWeight.Bold)
                )
            } else if (descriptor.isVariableWeight && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                FontFamily(
                    Font(
                        file = reg,
                        weight = FontWeight.Normal,
                        variationSettings = FontVariation.Settings(FontWeight.Normal, FontStyle.Normal)
                    ),
                    Font(
                        file = reg,
                        weight = FontWeight.Medium,
                        variationSettings = FontVariation.Settings(FontWeight.Medium, FontStyle.Normal)
                    ),
                    Font(
                        file = reg,
                        weight = FontWeight.SemiBold,
                        variationSettings = FontVariation.Settings(FontWeight.SemiBold, FontStyle.Normal)
                    ),
                    Font(
                        file = reg,
                        weight = FontWeight.Bold,
                        variationSettings = FontVariation.Settings(FontWeight.Bold, FontStyle.Normal)
                    )
                )
            } else {
                // Static single-file font or API 24-25 variable fallback:
                // Leaving bold unspecified lets Compose's FontSynthesis apply genuine synthetic bold.
                FontFamily(
                    Font(file = reg, weight = FontWeight.Normal)
                )
            }
        }.getOrNull()
    }
}
