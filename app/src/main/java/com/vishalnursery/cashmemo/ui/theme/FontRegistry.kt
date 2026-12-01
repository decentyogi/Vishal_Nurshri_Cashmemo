package com.vishalnursery.cashmemo.ui.theme

import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.model.AppFontOption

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

    fun resolveFontFamily(option: AppFontOption, customTypeface: Typeface?): FontFamily? {
        return when (option) {
            AppFontOption.SYSTEM_DEFAULT -> null
            AppFontOption.POPPINS -> poppinsFamily
            AppFontOption.HIND -> hindFamily
            AppFontOption.MARTEL_SANS -> martelSansFamily
            AppFontOption.VESPER_LIBRE -> vesperLibreFamily
            AppFontOption.YANTRA_MANAV -> yantramanavFamily
            AppFontOption.CUSTOM -> customTypeface?.let {
                FontFamily(androidx.compose.ui.text.font.Typeface(it))
            }
        }
    }

    fun previewFontFamily(option: AppFontOption, customTypeface: Typeface?): FontFamily {
        return resolveFontFamily(option, customTypeface) ?: FontFamily.Default
    }
}
