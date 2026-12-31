package studio.manjupets.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import studio.manjupets.ui.R

private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

private fun googleFamily(name: String, vararg weights: FontWeight): FontFamily {
    val googleFont = GoogleFont(name)
    return FontFamily(
        weights.map { weight ->
            Font(googleFont = googleFont, fontProvider = googleFontProvider, weight = weight)
        },
    )
}

val StudioDisplayFont = googleFamily(
    "Open Sans",
    FontWeight.SemiBold,
    FontWeight.Bold,
    FontWeight.ExtraBold,
)

val StudioBodyFont = googleFamily(
    "Open Sans",
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight.Bold,
)

val StudioTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = StudioDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.3).sp,
        color = Navy,
    ),
    headlineLarge = TextStyle(
        fontFamily = StudioDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp,
        color = Navy,
    ),
    headlineMedium = TextStyle(
        fontFamily = StudioDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.1).sp,
        color = Navy,
    ),
    headlineSmall = TextStyle(
        fontFamily = StudioDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = Navy,
    ),
    titleLarge = TextStyle(
        fontFamily = StudioDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = Navy,
    ),
    titleMedium = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = Navy,
    ),
    titleSmall = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = Navy,
    ),
    bodyLarge = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = BodyGray,
    ),
    bodySmall = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = Muted,
    ),
    labelLarge = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = StudioBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)
