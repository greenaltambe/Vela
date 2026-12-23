package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.greenaltambe.vela.core.settings.AppFont
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource
import vela.shared.generated.resources.Res
import vela.shared.generated.resources.archivo_condensed_bold
import vela.shared.generated.resources.archivo_condensed_semibold
import vela.shared.generated.resources.atkinson_bold
import vela.shared.generated.resources.atkinson_medium
import vela.shared.generated.resources.atkinson_regular
import vela.shared.generated.resources.atkinson_semibold
import vela.shared.generated.resources.figtree_bold
import vela.shared.generated.resources.figtree_medium
import vela.shared.generated.resources.figtree_regular
import vela.shared.generated.resources.figtree_semibold
import vela.shared.generated.resources.inter_bold
import vela.shared.generated.resources.inter_medium
import vela.shared.generated.resources.inter_regular
import vela.shared.generated.resources.inter_semibold
import vela.shared.generated.resources.literata_bold
import vela.shared.generated.resources.literata_medium
import vela.shared.generated.resources.literata_regular
import vela.shared.generated.resources.literata_semibold
import vela.shared.generated.resources.nunito_bold
import vela.shared.generated.resources.nunito_medium
import vela.shared.generated.resources.nunito_regular
import vela.shared.generated.resources.nunito_semibold
import vela.shared.generated.resources.roboto_bold
import vela.shared.generated.resources.roboto_medium
import vela.shared.generated.resources.roboto_regular
import vela.shared.generated.resources.roboto_semibold

/** The font of the titles and that of all other text; most looks have one for both. */
data class VelaFonts(val titles: FontFamily, val text: FontFamily = titles)

/**
 * The files behind each [AppFont]. All are under the SIL Open Font License (THIRD_PARTY_NOTICES.md) and hold Latin letters only: a letter that is not there
 * comes from the system's font. `tools/fonts.py` makes them. Only the font in use is read.
 */
@Composable
fun velaFonts(font: AppFont): VelaFonts {
    val text = when (font) {
        AppFont.FIGTREE -> four(Res.font.figtree_regular, Res.font.figtree_medium, Res.font.figtree_semibold, Res.font.figtree_bold)
        AppFont.YOUTUBE, AppFont.ROBOTO -> four(Res.font.roboto_regular, Res.font.roboto_medium, Res.font.roboto_semibold, Res.font.roboto_bold)
        AppFont.INTER -> four(Res.font.inter_regular, Res.font.inter_medium, Res.font.inter_semibold, Res.font.inter_bold)
        AppFont.NUNITO -> four(Res.font.nunito_regular, Res.font.nunito_medium, Res.font.nunito_semibold, Res.font.nunito_bold)
        AppFont.ATKINSON -> four(Res.font.atkinson_regular, Res.font.atkinson_medium, Res.font.atkinson_semibold, Res.font.atkinson_bold)
        AppFont.LITERATA -> four(Res.font.literata_regular, Res.font.literata_medium, Res.font.literata_semibold, Res.font.literata_bold)
        AppFont.SYSTEM -> FontFamily.Default
    }
    // YouTube's own title font (YouTube Marquee) may not be shipped; Archivo at three quarters of its width is the closest free one.
    val titles = if (font == AppFont.YOUTUBE) family(Res.font.archivo_condensed_semibold to FontWeight.SemiBold, Res.font.archivo_condensed_bold to FontWeight.Bold) else text
    return remember(titles, text) { VelaFonts(titles, text) }
}

@Composable
private fun four(regular: FontResource, medium: FontResource, semibold: FontResource, bold: FontResource): FontFamily =
    family(regular to FontWeight.Normal, medium to FontWeight.Medium, semibold to FontWeight.SemiBold, bold to FontWeight.Bold)

@Composable
private fun family(vararg files: Pair<FontResource, FontWeight>): FontFamily {
    val fonts = files.map { (file, weight) -> Font(file, weight) }
    return remember(fonts) { FontFamily(fonts) }
}

/** [content] in another font than the app's: a sample of it on the page where the font is chosen. */
@Composable
fun FontSample(font: AppFont, content: @Composable () -> Unit) {
    val fonts = velaFonts(font)
    val scale = MaterialTheme.typography
    MaterialTheme(typography = remember(scale, fonts) { scale.withFonts(fonts) }, content = content)
}
