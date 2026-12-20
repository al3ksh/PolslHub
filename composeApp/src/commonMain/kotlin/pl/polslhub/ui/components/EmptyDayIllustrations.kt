@file:Suppress("MagicNumber")

package pl.polslhub.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

// Hand-converted from the approved docs/mockups/empty-day SVGs (320x200 viewBox, 2px round strokes).
// Generated once from the SVG sources; dashes of the keyboard in "Pc" are expanded to separate segments.

/** One empty-day illustration with its paired caption. */
internal class EmptyDayArt(val caption: String, val image: ImageVector)

/** All empty-day illustrations; the screen picks one at random whenever a free day is shown. */
internal val EmptyDayIllustrations: List<EmptyDayArt> by lazy {
    listOf(
        EmptyDayArt("Wolne. Skrzynka sama się nie wypije.", buildSkrzynka()),
        EmptyDayArt("Zajęcia tylko w klubie.", buildKlub()),
        EmptyDayArt("Zero zajęć. Pełen serial.", buildKanapa()),
        EmptyDayArt("Budzik ma wolne.", buildLozko()),
        EmptyDayArt("Czas nadrobić… albo nie.", buildKawa()),
        EmptyDayArt("Wolne. Hamak już rozwieszony.", buildHamak()),
        EmptyDayArt("Zero zajęć. Jeszcze jedna runda.", buildKonsola()),
        EmptyDayArt("Wolne. Ranked czeka.", buildPc()),
    )
}

private inline fun emptyDayVector(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "EmptyDay$name",
        defaultWidth = 320.dp,
        defaultHeight = 200.dp,
        viewportWidth = 320f,
        viewportHeight = 200f,
    ).apply(block).build()

private fun ImageVector.Builder.shape(
    d: String,
    fill: Long? = null,
    fillAlpha: Float = 1f,
    stroke: Long? = null,
    strokeAlpha: Float = 1f,
    width: Float = 2f,
    butt: Boolean = false,
) {
    addPath(
        pathData = PathParser().parsePathString(d).toNodes(),
        fill = fill?.let { SolidColor(Color(it)) },
        fillAlpha = fillAlpha,
        stroke = stroke?.let { SolidColor(Color(it)) },
        strokeAlpha = strokeAlpha,
        strokeLineWidth = width,
        strokeLineCap = if (butt) StrokeCap.Butt else StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}

private fun buildSkrzynka(): ImageVector = emptyDayVector("Skrzynka") {
    shape("M48 175A112 7 0 1 0 272 175A112 7 0 1 0 48 175Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M96 46V62C96 72 87 74 87 88V130H113V88C113 74 104 72 104 62V46Z", fill = 0xFFD9A441, fillAlpha = 0.22f, stroke = 0xFFCFCFCF)
    shape("M136 46V62C136 72 127 74 127 88V130H153V88C153 74 144 72 144 62V46Z", fill = 0xFFD9A441, fillAlpha = 0.22f, stroke = 0xFFCFCFCF)
    shape("M176 46V62C176 72 167 74 167 88V130H193V88C193 74 184 72 184 62V46Z", fill = 0xFFD9A441, fillAlpha = 0.22f, stroke = 0xFFCFCFCF)
    shape("M216 46V62C216 72 207 74 207 88V130H233V88C233 74 224 72 224 62V46Z", fill = 0xFFD9A441, fillAlpha = 0.22f, stroke = 0xFFCFCFCF)
    shape("M95 39H105A2 2 0 0 1 107 41V44A2 2 0 0 1 105 46H95A2 2 0 0 1 93 44V41A2 2 0 0 1 95 39Z", fill = 0xFFD9A441, stroke = 0xFFD9A441)
    shape("M135 39H145A2 2 0 0 1 147 41V44A2 2 0 0 1 145 46H135A2 2 0 0 1 133 44V41A2 2 0 0 1 135 39Z", fill = 0xFFD9A441, stroke = 0xFFD9A441)
    shape("M175 39H185A2 2 0 0 1 187 41V44A2 2 0 0 1 185 46H175A2 2 0 0 1 173 44V41A2 2 0 0 1 175 39Z", fill = 0xFFD9A441, stroke = 0xFFD9A441)
    shape("M215 39H225A2 2 0 0 1 227 41V44A2 2 0 0 1 225 46H215A2 2 0 0 1 213 44V41A2 2 0 0 1 215 39Z", fill = 0xFFD9A441, stroke = 0xFFD9A441)
    shape("M89 90H111A2 2 0 0 1 113 92V106A2 2 0 0 1 111 108H89A2 2 0 0 1 87 106V92A2 2 0 0 1 89 90Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M129 90H151A2 2 0 0 1 153 92V106A2 2 0 0 1 151 108H129A2 2 0 0 1 127 106V92A2 2 0 0 1 129 90Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M169 90H191A2 2 0 0 1 193 92V106A2 2 0 0 1 191 108H169A2 2 0 0 1 167 106V92A2 2 0 0 1 169 90Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M209 90H231A2 2 0 0 1 233 92V106A2 2 0 0 1 231 108H209A2 2 0 0 1 207 106V92A2 2 0 0 1 209 90Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M92 99H108M132 99H148M172 99H188M212 99H228", stroke = 0xFFD9A441)
    shape("M93 76V84M133 76V84M173 76V84M213 76V84", stroke = 0xFFCFCFCF, strokeAlpha = 0.45f)
    shape("M64 112H256A4 4 0 0 1 260 116V120A4 4 0 0 1 256 124H64A4 4 0 0 1 60 120V116A4 4 0 0 1 64 112Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M62 124H258V166Q258 172 252 172H68Q62 172 62 166Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M90 134H230A6 6 0 0 1 236 140V140A6 6 0 0 1 230 146H90A6 6 0 0 1 84 140V140A6 6 0 0 1 90 134Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M62 156H258", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f)
    shape("M76 124V172M244 124V172", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f)
    shape("M269 171A7 2.5 0 1 0 283 171A7 2.5 0 1 0 269 171Z", fill = 0xFFD9A441, stroke = 0xFFD9A441)
    shape("M269 169A7 2.5 0 1 0 283 169A7 2.5 0 1 0 269 169Z", fill = 0xFFD9A441, fillAlpha = 0.5f, stroke = 0xFFD9A441)
}

private fun buildKlub(): ImageVector = emptyDayVector("Klub") {
    shape("M20 176A140 6 0 1 0 300 176A140 6 0 1 0 20 176Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M26 172V108H72V172", fill = 0xFF242424, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M22 108H76", stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M40 120H46A2 2 0 0 1 48 122V132A2 2 0 0 1 46 134H40A2 2 0 0 1 38 132V122A2 2 0 0 1 40 120Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M56 120H62A2 2 0 0 1 64 122V132A2 2 0 0 1 62 134H56A2 2 0 0 1 54 132V122A2 2 0 0 1 56 120Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M40 142H46A2 2 0 0 1 48 144V154A2 2 0 0 1 46 156H40A2 2 0 0 1 38 154V144A2 2 0 0 1 40 142Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M56 142H62A2 2 0 0 1 64 144V154A2 2 0 0 1 62 156H56A2 2 0 0 1 54 154V144A2 2 0 0 1 56 142Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M248 172V92H294V172", fill = 0xFF242424, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M244 92H298", stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M262 106H268A2 2 0 0 1 270 108V118A2 2 0 0 1 268 120H262A2 2 0 0 1 260 118V108A2 2 0 0 1 262 106Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M278 106H284A2 2 0 0 1 286 108V118A2 2 0 0 1 284 120H278A2 2 0 0 1 276 118V108A2 2 0 0 1 278 106Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M262 130H268A2 2 0 0 1 270 132V142A2 2 0 0 1 268 144H262A2 2 0 0 1 260 142V132A2 2 0 0 1 262 130Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M278 130H284A2 2 0 0 1 286 132V142A2 2 0 0 1 284 144H278A2 2 0 0 1 276 142V132A2 2 0 0 1 278 130Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M72 172V64H248V172Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M64 64V52H256V64Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M82 64V172M238 64V172", stroke = 0xFFCFCFCF, strokeAlpha = 0.25f)
    shape("M112 76H208A6 6 0 0 1 214 82V100A6 6 0 0 1 208 106H112A6 6 0 0 1 106 100V82A6 6 0 0 1 112 76Z", fill = 0xFF1E1E1E, stroke = 0xFFB58CD9, strokeAlpha = 0.35f, width = 5f)
    shape("M112 76H208A6 6 0 0 1 214 82V100A6 6 0 0 1 208 106H112A6 6 0 0 1 106 100V82A6 6 0 0 1 112 76Z", fill = 0xFF1E1E1E, stroke = 0xFFB58CD9)
    shape("M123 84V98M137 84L124.5 91L137 98", stroke = 0xFFB58CD9)
    shape("M145 84V98H157", stroke = 0xFFB58CD9)
    shape("M165 84V93Q165 98 171 98Q177 98 177 93V84", stroke = 0xFFB58CD9)
    shape("M185 98V84H192Q198 84 198 88Q198 91 192 91H185M192 91Q198 91 198 94.5Q198 98 192 98H185", stroke = 0xFFB58CD9)
    shape("M87 118H111A3 3 0 0 1 114 121V145A3 3 0 0 1 111 148H87A3 3 0 0 1 84 145V121A3 3 0 0 1 87 118Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M209 118H233A3 3 0 0 1 236 121V145A3 3 0 0 1 233 148H209A3 3 0 0 1 206 145V121A3 3 0 0 1 209 118Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M86 120H112V146H86Z", fill = 0xFFB58CD9, fillAlpha = 0.16f)
    shape("M208 120H234V146H208Z", fill = 0xFFB58CD9, fillAlpha = 0.16f)
    shape("M99 118V148M84 133H114M221 118V148M206 133H236", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f)
    shape("M142 172V138Q142 128 160 128Q178 128 178 138V172Z", fill = 0xFFB58CD9, fillAlpha = 0.22f, stroke = 0xFFCFCFCF)
    shape("M160 128V172", stroke = 0xFFCFCFCF, strokeAlpha = 0.35f)
    shape("M169.4 152A1.6 1.6 0 1 0 172.6 152A1.6 1.6 0 1 0 169.4 152Z", fill = 0xFFCFCFCF)
    shape("M135.5 170H184.5A1.5 1.5 0 0 1 186 171.5V172.5A1.5 1.5 0 0 1 184.5 174H135.5A1.5 1.5 0 0 1 134 172.5V171.5A1.5 1.5 0 0 1 135.5 170Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M116 150V172M204 150V172", stroke = 0xFFCFCFCF, width = 3f)
    shape("M116 154Q160 172 204 154", stroke = 0xFFB58CD9)
    group(rotate = -20f, pivotX = 46f, pivotY = 76f) {
        shape("M41.5 76A4.5 3.3 0 1 0 50.5 76A4.5 3.3 0 1 0 41.5 76Z", fill = 0xFFB58CD9, stroke = 0xFFB58CD9)
    }
    shape("M49.5 74V56Q50 62 57 64", stroke = 0xFFB58CD9)
    group(rotate = -20f, pivotX = 274f, pivotY = 62f) {
        shape("M269.5 62A4.5 3.3 0 1 0 278.5 62A4.5 3.3 0 1 0 269.5 62Z", fill = 0xFFB58CD9, stroke = 0xFFB58CD9)
    }
    shape("M277.5 60V42Q278 48 285 50", stroke = 0xFFB58CD9)
    group(rotate = -20f, pivotX = 292f, pivotY = 76f) {
        shape("M288.2 76A3.8 2.8 0 1 0 295.8 76A3.8 2.8 0 1 0 288.2 76Z", fill = 0xFFB58CD9, fillAlpha = 0.6f, stroke = 0xFFB58CD9)
    }
    shape("M295 74.5V62", stroke = 0xFFB58CD9, strokeAlpha = 0.6f)
}

private fun buildKanapa(): ImageVector = emptyDayVector("Kanapa") {
    shape("M32 175A128 7 0 1 0 288 175A128 7 0 1 0 32 175Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M135 22H185A3 3 0 0 1 188 25V59A3 3 0 0 1 185 62H135A3 3 0 0 1 132 59V25A3 3 0 0 1 135 22Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M139 28H181A1 1 0 0 1 182 29V55A1 1 0 0 1 181 56H139A1 1 0 0 1 138 55V29A1 1 0 0 1 139 28Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M138 56V48L150 38L158 46L166 40L182 52V56Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.7f)
    shape("M164 34A4 4 0 1 0 172 34A4 4 0 1 0 164 34Z", fill = 0xFFD9805F, stroke = 0xFFD9805F)
    shape("M74 76H246A18 18 0 0 1 264 94V134A18 18 0 0 1 246 152H74A18 18 0 0 1 56 134V94A18 18 0 0 1 74 76Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M84 84H142A12 12 0 0 1 154 96V116A12 12 0 0 1 142 128H84A12 12 0 0 1 72 116V96A12 12 0 0 1 84 84Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M178 84H236A12 12 0 0 1 248 96V116A12 12 0 0 1 236 128H178A12 12 0 0 1 166 116V96A12 12 0 0 1 178 84Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M59 154H261A3 3 0 0 1 264 157V161A3 3 0 0 1 261 164H59A3 3 0 0 1 56 161V157A3 3 0 0 1 59 154Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M70 164H76A2 2 0 0 1 78 166V170A2 2 0 0 1 76 172H70A2 2 0 0 1 68 170V166A2 2 0 0 1 70 164Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M244 164H250A2 2 0 0 1 252 166V170A2 2 0 0 1 250 172H244A2 2 0 0 1 242 170V166A2 2 0 0 1 244 164Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M72 132Q72 122 82 122H238Q248 122 248 132V156H72Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M76 128H244", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f)
    shape("M160 128V156", stroke = 0xFFCFCFCF, strokeAlpha = 0.6f)
    shape("M59 98H63A13 13 0 0 1 76 111V147A13 13 0 0 1 63 160H59A13 13 0 0 1 46 147V111A13 13 0 0 1 59 98Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M257 98H261A13 13 0 0 1 274 111V147A13 13 0 0 1 261 160H257A13 13 0 0 1 244 147V111A13 13 0 0 1 257 98Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M61 108V150M259 108V150", stroke = 0xFFCFCFCF, strokeAlpha = 0.25f)
    group(rotate = -8f, pivotX = 92f, pivotY = 112f) {
        shape("M87 94H99A9 9 0 0 1 108 103V117A9 9 0 0 1 99 126H87A9 9 0 0 1 78 117V103A9 9 0 0 1 87 94Z", fill = 0xFFD9805F, fillAlpha = 0.35f, stroke = 0xFFD9805F)
        shape("M84 100L102 120M102 100L84 120", stroke = 0xFFD9805F, strokeAlpha = 0.5f)
    }
    shape("M106 131A28 5 0 1 0 162 131A28 5 0 1 0 106 131Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M108 127A26 6 0 1 0 160 127A26 6 0 1 0 108 127Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M109 127L154 119.5Q161.5 123.25 156.5 129.5Q154 132 146.5 132Z", fill = 0xFFD9805F, fillAlpha = 0.45f, stroke = 0xFFD9805F)
    shape("M128.75 126.4A2.75 2.75 0 1 0 134.25 126.4A2.75 2.75 0 1 0 128.75 126.4Z", fill = 0xFFD9805F)
    shape("M143 126.4A2.25 2.25 0 1 0 147.5 126.4A2.25 2.25 0 1 0 143 126.4Z", fill = 0xFFD9805F)
    shape("M186 131A18 3 0 1 0 222 131A18 3 0 1 0 186 131Z", fill = 0xFF000, fillAlpha = 0.4f)
    group(rotate = -6f, pivotX = 205f, pivotY = 126f) {
        shape("M193 122H217A3 3 0 0 1 220 125V127A3 3 0 0 1 217 130H193A3 3 0 0 1 190 127V125A3 3 0 0 1 193 122Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    }
    shape("M195.6 125.5A1.4 1.4 0 1 0 198.4 125.5A1.4 1.4 0 1 0 195.6 125.5Z", fill = 0xFFD9805F)
    shape("M202.9 124.5A1.1 1.1 0 1 0 205.1 124.5A1.1 1.1 0 1 0 202.9 124.5Z", fill = 0xFFCFCFCF)
    shape("M208.9 123.8A1.1 1.1 0 1 0 211.1 123.8A1.1 1.1 0 1 0 208.9 123.8Z", fill = 0xFFCFCFCF)
    shape("M288 172V70", stroke = 0xFFCFCFCF, width = 3f)
    shape("M274 72L280 46H296L302 72Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M276 60H300", stroke = 0xFFD9805F, strokeAlpha = 0.6f)
    shape("M276 172A12 3 0 1 0 300 172A12 3 0 1 0 276 172Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M14 173A16 3 0 1 0 46 173A16 3 0 1 0 14 173Z", fill = 0xFF000, fillAlpha = 0.3f)
    shape("M30 158V140", stroke = 0xFFCFCFCF, strokeAlpha = 0.7f)
    shape("M30 148Q14 146 12 130Q28 130 30 148Z M30 140Q46 138 50 122Q34 122 30 140Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, strokeAlpha = 0.7f)
    shape("M18 158H42L39 172H21Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF, strokeAlpha = 0.7f)
}

private fun buildLozko(): ImageVector = emptyDayVector("Lozko") {
    shape("M30 176A132 6 0 1 0 294 176A132 6 0 1 0 30 176Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M33 130H81A3 3 0 0 1 84 133V169A3 3 0 0 1 81 172H33A3 3 0 0 1 30 169V133A3 3 0 0 1 33 130Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M29 126H85A3 3 0 0 1 88 129V130A3 3 0 0 1 85 133H29A3 3 0 0 1 26 130V129A3 3 0 0 1 29 126Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M30 151H84", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f)
    shape("M55 141A2 2 0 1 0 59 141A2 2 0 1 0 55 141Z", fill = 0xFFCFCFCF)
    shape("M55 162A2 2 0 1 0 59 162A2 2 0 1 0 55 162Z", fill = 0xFFCFCFCF)
    shape("M44 126L42 118M70 126L72 118", stroke = 0xFFCFCFCF)
    shape("M41 125A16 3 0 1 0 73 125A16 3 0 1 0 41 125Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M45 96Q50 88 56 92M69 96Q64 88 58 92", stroke = 0xFF7FA6D9)
    shape("M57 88V84", stroke = 0xFF7FA6D9)
    shape("M41 108A16 16 0 1 0 73 108A16 16 0 1 0 41 108Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M45 108A12 12 0 1 0 69 108A12 12 0 1 0 45 108Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF, strokeAlpha = 0.4f)
    shape("M57 108L57 99M57 108L63 111", stroke = 0xFFCFCFCF)
    shape("M56 98.5A1 1 0 1 0 58 98.5A1 1 0 1 0 56 98.5Z", fill = 0xFFCFCFCF)
    shape("M56 117.5A1 1 0 1 0 58 117.5A1 1 0 1 0 56 117.5Z", fill = 0xFFCFCFCF)
    shape("M46.5 108A1 1 0 1 0 48.5 108A1 1 0 1 0 46.5 108Z", fill = 0xFFCFCFCF)
    shape("M65.5 108A1 1 0 1 0 67.5 108A1 1 0 1 0 65.5 108Z", fill = 0xFFCFCFCF)
    group(translationX = 8f, translationY = 0f) {
        shape("M94 100H96A4 4 0 0 1 100 104V166A4 4 0 0 1 96 170H94A4 4 0 0 1 90 166V104A4 4 0 0 1 94 100Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
        shape("M95 156H285A3 3 0 0 1 288 159V163A3 3 0 0 1 285 166H95A3 3 0 0 1 92 163V159A3 3 0 0 1 95 156Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
        shape("M94 164H98A2 2 0 0 1 100 166V170A2 2 0 0 1 98 172H94A2 2 0 0 1 92 170V166A2 2 0 0 1 94 164Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
        shape("M282 164H286A2 2 0 0 1 288 166V170A2 2 0 0 1 286 172H282A2 2 0 0 1 280 170V166A2 2 0 0 1 282 164Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
        shape("M284 128H286A4 4 0 0 1 290 132V164A4 4 0 0 1 286 168H284A4 4 0 0 1 280 164V132A4 4 0 0 1 284 128Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
        shape("M104 136H276A6 6 0 0 1 282 142V152A6 6 0 0 1 276 158H104A6 6 0 0 1 98 152V142A6 6 0 0 1 104 136Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
        shape("M117 116H141A11 11 0 0 1 152 127V129A11 11 0 0 1 141 140H117A11 11 0 0 1 106 129V127A11 11 0 0 1 117 116Z", fill = 0xFFCFCFCF, fillAlpha = 0.14f, stroke = 0xFFCFCFCF)
        shape("M116 122H142", stroke = 0xFFCFCFCF, strokeAlpha = 0.3f)
        shape("M120 124Q122 108 136 108Q150 109 150 124Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
        shape("M148 138C154 110 192 102 216 114C238 124 262 120 282 128V158H156Q143 158 145 148Q146 142 148 138Z", fill = 0xFF2A2A2A)
        shape("M148 138C154 110 192 102 216 114C238 124 262 120 282 128V158H156Q143 158 145 148Q146 142 148 138Z", fill = 0xFF7FA6D9, fillAlpha = 0.3f, stroke = 0xFF7FA6D9)
        shape("M160 140C166 120 190 114 204 120M214 124C236 134 256 130 276 136", stroke = 0xFF7FA6D9, strokeAlpha = 0.5f)
        shape("M156 150H280", stroke = 0xFF7FA6D9, strokeAlpha = 0.5f)
    }
    shape("M246 78H256L246 90H258", stroke = 0xFF7FA6D9)
    shape("M268 58H276L268 68H278", stroke = 0xFF7FA6D9, strokeAlpha = 0.7f)
    shape("M288 42H294L288 50H296", stroke = 0xFF7FA6D9, strokeAlpha = 0.45f)
}

private fun buildKawa(): ImageVector = emptyDayVector("Kawa") {
    shape("M36 188A124 5 0 1 0 284 188A124 5 0 1 0 36 188Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M54 172V182M266 172V182", stroke = 0xFFCFCFCF, width = 8f)
    shape("M62 118H258L284 156H36Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M39 156H281A3 3 0 0 1 284 159V165A3 3 0 0 1 281 168H39A3 3 0 0 1 36 165V159A3 3 0 0 1 39 156Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M52 168V186M268 168V186", stroke = 0xFF3A3A3A, width = 8f)
    shape("M48 150A68 7 0 1 0 184 150A68 7 0 1 0 48 150Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M78 70H156Q160 70 160 74V136H74V74Q74 70 78 70Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M82 76H152A2 2 0 0 1 154 78V128A2 2 0 0 1 152 130H82A2 2 0 0 1 80 128V78A2 2 0 0 1 82 76Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M88 86H116M88 94H140M88 102H128M88 110H146", stroke = 0xFFCFCFCF, strokeAlpha = 0.55f)
    shape("M58 152H174L166 136H66Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M58 152H174V157Q174 158 172 158H60Q58 158 58 157Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M104 152H128", stroke = 0xFFCFCFCF, strokeAlpha = 0.6f)
    shape("M82 142H150", stroke = 0xFFCFCFCF, strokeAlpha = 0.25f)
    shape("M186 148A30 7 0 1 0 246 148A30 7 0 1 0 186 148Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M190 146A26 6.5 0 1 0 242 146A26 6.5 0 1 0 190 146Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M200 118V142C200 148 232 148 232 142V118Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M232 124H237Q244 124 244 132Q244 140 236 140H231", stroke = 0xFFCFCFCF)
    shape("M200 118A16 5.5 0 1 0 232 118A16 5.5 0 1 0 200 118Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M203.5 118.5A12.5 3.8 0 1 0 228.5 118.5A12.5 3.8 0 1 0 203.5 118.5Z", fill = 0xFFC58A5B, fillAlpha = 0.6f)
    shape("M206 130V138", stroke = 0xFFCFCFCF, strokeAlpha = 0.35f)
    shape("M210 106Q204 100 210 94Q216 88 210 82M222 108Q216 102 222 96Q228 90 222 84", stroke = 0xFFC58A5B, strokeAlpha = 0.8f)
    shape("M244 134A14 3 0 1 0 272 134A14 3 0 1 0 244 134Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M248 120H268L265 134Q265 136 262 136H254Q251 136 251 134Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M258 120V104M258 110Q248 104 246 94Q254 94 258 104M258 108Q268 100 272 88Q262 90 258 102", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
}

private fun buildHamak(): ImageVector = emptyDayVector("Hamak") {
    shape("M24 176A136 6 0 1 0 296 176A136 6 0 1 0 24 176Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M256 40A12 12 0 1 0 280 40A12 12 0 1 0 256 40Z", fill = 0xFFE0B85A, fillAlpha = 0.3f, stroke = 0xFFE0B85A)
    shape("M268 18V22M268 58V62M246 40H250M286 40H290M252 24L255 27M281 53L284 56M284 24L281 27M255 53L252 56", stroke = 0xFFE0B85A, strokeAlpha = 0.7f)
    shape("M52 173A20 4 0 1 0 92 173A20 4 0 1 0 52 173Z", fill = 0xFF000, fillAlpha = 0.3f)
    shape("M64 172Q68 120 63 78H77Q78 120 80 172Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M66 100H78M66 120H79M65 140H79M66 158H80", stroke = 0xFFCFCFCF, strokeAlpha = 0.3f)
    shape("M70 78Q54 62 38 74Q52 68 70 78ZM70 78Q60 54 44 54Q60 56 70 78ZM70 78Q80 56 98 58Q82 60 70 78ZM70 78Q88 66 104 80Q90 72 70 78Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M78 90Q92 92 102 108", stroke = 0xFFCFCFCF)
    group(translationX = 320f, translationY = 0f) {
        group(scaleX = -1f, scaleY = 1f) {
            shape("M52 173A20 4 0 1 0 92 173A20 4 0 1 0 52 173Z", fill = 0xFF000, fillAlpha = 0.3f)
            shape("M64 172Q68 120 63 78H77Q78 120 80 172Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
            shape("M66 100H78M66 120H79M65 140H79M66 158H80", stroke = 0xFFCFCFCF, strokeAlpha = 0.3f)
            shape("M70 78Q54 62 38 74Q52 68 70 78ZM70 78Q60 54 44 54Q60 56 70 78ZM70 78Q80 56 98 58Q82 60 70 78ZM70 78Q88 66 104 80Q90 72 70 78Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
            shape("M78 90Q92 92 102 108", stroke = 0xFFCFCFCF)
        }
    }
    shape("M102 108C122 148 198 148 218 108C204 164 116 164 102 108Z", fill = 0xFFE0B85A, fillAlpha = 0.3f, stroke = 0xFFE0B85A)
    shape("M110 118C130 150 190 150 210 118", stroke = 0xFFE0B85A, strokeAlpha = 0.5f)
    shape("M138 139A22 3 0 1 0 182 139A22 3 0 1 0 138 139Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M144 136Q144 120 160 120Q176 120 176 136Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M136 136A24 4.5 0 1 0 184 136A24 4.5 0 1 0 136 136Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M145 130Q160 134 175 130", stroke = 0xFFE0B85A)
    group(rotate = 70f, pivotX = 142f, pivotY = 172f) {
        shape("M137 172A5 9 0 1 0 147 172A5 9 0 1 0 137 172Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    }
    group(rotate = 74f, pivotX = 166f, pivotY = 171f) {
        shape("M161 171A5 9 0 1 0 171 171A5 9 0 1 0 161 171Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    }
    shape("M136 170Q141 167 146 170M160 169Q165 166 170 169", stroke = 0xFFE0B85A)
}

private fun buildKonsola(): ImageVector = emptyDayVector("Konsola") {
    shape("M42 173A118 5 0 1 0 278 173A118 5 0 1 0 42 173Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M76 189A84 4 0 1 0 244 189A84 4 0 1 0 76 189Z", fill = 0xFF000, fillAlpha = 0.3f)
    shape("M80 144V172M240 144V172", stroke = 0xFF3A3A3A, width = 6f)
    shape("M70 114H250A4 4 0 0 1 254 118V140A4 4 0 0 1 250 144H70A4 4 0 0 1 66 140V118A4 4 0 0 1 70 114Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M66 124H254", stroke = 0xFFCFCFCF, strokeAlpha = 0.4f)
    shape("M160 124V144", stroke = 0xFFCFCFCF, strokeAlpha = 0.4f)
    shape("M86 130H146A2 2 0 0 1 148 132V136A2 2 0 0 1 146 138H86A2 2 0 0 1 84 136V132A2 2 0 0 1 86 130Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF, strokeAlpha = 0.4f)
    shape("M174 130H234A2 2 0 0 1 236 132V136A2 2 0 0 1 234 138H174A2 2 0 0 1 172 136V132A2 2 0 0 1 174 130Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF, strokeAlpha = 0.4f)
    shape("M110 114L114 108H126L130 114ZM190 114L194 108H206L210 114Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M88 26H232A6 6 0 0 1 238 32V102A6 6 0 0 1 232 108H88A6 6 0 0 1 82 102V32A6 6 0 0 1 88 26Z", fill = 0xFF3A3A3A, stroke = 0xFF6FB3B8, strokeAlpha = 0.3f, width = 5f)
    shape("M88 26H232A6 6 0 0 1 238 32V102A6 6 0 0 1 232 108H88A6 6 0 0 1 82 102V32A6 6 0 0 1 88 26Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M91 33H229A2 2 0 0 1 231 35V93A2 2 0 0 1 229 95H91A2 2 0 0 1 89 93V35A2 2 0 0 1 91 33Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M89 85H231V93Q231 95 229 95H91Q89 95 89 93Z", fill = 0xFF6FB3B8, fillAlpha = 0.3f)
    shape("M89 85H231", stroke = 0xFF6FB3B8, strokeAlpha = 0.8f)
    shape("M105.5 68H132.5A1.5 1.5 0 0 1 134 69.5V73.5A1.5 1.5 0 0 1 132.5 75H105.5A1.5 1.5 0 0 1 104 73.5V69.5A1.5 1.5 0 0 1 105.5 68Z", fill = 0xFF6FB3B8, fillAlpha = 0.3f, stroke = 0xFF6FB3B8, width = 1.6f)
    shape("M179.5 58H210.5A1.5 1.5 0 0 1 212 59.5V63.5A1.5 1.5 0 0 1 210.5 65H179.5A1.5 1.5 0 0 1 178 63.5V59.5A1.5 1.5 0 0 1 179.5 58Z", fill = 0xFF6FB3B8, fillAlpha = 0.3f, stroke = 0xFF6FB3B8, width = 1.6f)
    shape("M169 46A3 3 0 1 0 175 46A3 3 0 1 0 169 46Z", fill = 0xFF6FB3B8)
    shape("M181 44A3 3 0 1 0 187 44A3 3 0 1 0 181 44Z", fill = 0xFF6FB3B8)
    shape("M193 46A3 3 0 1 0 199 46A3 3 0 1 0 193 46Z", fill = 0xFF6FB3B8)
    shape("M116.4 58A2.6 2.6 0 1 0 121.6 58A2.6 2.6 0 1 0 116.4 58Z", fill = 0xFF6FB3B8)
    shape("M146.5 70H155.5A2.5 2.5 0 0 1 158 72.5V82.5A2.5 2.5 0 0 1 155.5 85H146.5A2.5 2.5 0 0 1 144 82.5V72.5A2.5 2.5 0 0 1 146.5 70Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M147.2 76A1.3 1.3 0 1 0 149.8 76A1.3 1.3 0 1 0 147.2 76Z", fill = 0xFFCFCFCF)
    shape("M152.2 76A1.3 1.3 0 1 0 154.8 76A1.3 1.3 0 1 0 152.2 76Z", fill = 0xFFCFCFCF)
    shape("M95 40H112", stroke = 0xFFCFCFCF, strokeAlpha = 0.6f)
    shape("M96 169H224V175H96Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M104 175V187M216 175V187", stroke = 0xFF3A3A3A, width = 6f)
    shape("M122 170A38 3 0 1 0 198 170A38 3 0 1 0 122 170Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M 148.8 146.6 H 171.2 C 175.2 146.6 177.6 149 178.4 153.8 L 179.2 163.4 C 179.2 167.4 176.8 169 174.4 169 C 171.2 169 169.6 167.4 168 164.2 H 152 C 150.4 167.4 148.8 169 145.6 169 C 143.2 169 140.8 167.4 140.8 163.4 L 141.6 153.8 C 142.4 149 144.8 146.6 148.8 146.6 Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M 148.4 151 H 150.8 V 153.4 H 153.2 V 155.8 H 150.8 V 158.2 H 148.4 V 155.8 H 146 V 153.4 H 148.4 Z", fill = 0xFFCFCFCF)
    shape("M 169.04 151.4 A 1.36 1.36 0 1 0 171.76 151.4 A 1.36 1.36 0 1 0 169.04 151.4 Z M 172.24 154.6 A 1.36 1.36 0 1 0 174.96 154.6 A 1.36 1.36 0 1 0 172.24 154.6 Z M 169.04 157.8 A 1.36 1.36 0 1 0 171.76 157.8 A 1.36 1.36 0 1 0 169.04 157.8 Z M 165.84 154.6 A 1.36 1.36 0 1 0 168.56 154.6 A 1.36 1.36 0 1 0 165.84 154.6 Z", fill = 0xFF6FB3B8)
    shape("M 152.16 160.2 A 2.24 2.24 0 1 0 156.64 160.2 A 2.24 2.24 0 1 0 152.16 160.2 Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, width = 1.2f)
    shape("M 163.36 160.2 A 2.24 2.24 0 1 0 167.84 160.2 A 2.24 2.24 0 1 0 163.36 160.2 Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF, width = 1.2f)
}

private fun buildPc(): ImageVector = emptyDayVector("Pc") {
    shape("M30 186A130 5 0 1 0 290 186A130 5 0 1 0 30 186Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M46 166V184M274 166V184", stroke = 0xFF3A3A3A, width = 8f)
    shape("M50 130H270L294 158H26Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M29 158H291A3 3 0 0 1 294 161V165A3 3 0 0 1 291 168H29A3 3 0 0 1 26 165V161A3 3 0 0 1 29 158Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M83 20H237A7 7 0 0 1 244 27V107A7 7 0 0 1 237 114H83A7 7 0 0 1 76 107V27A7 7 0 0 1 83 20Z", stroke = 0xFF7FC48A, strokeAlpha = 0.16f, width = 6f)
    shape("M86 24H234A6 6 0 0 1 240 30V104A6 6 0 0 1 234 110H86A6 6 0 0 1 80 104V30A6 6 0 0 1 86 24Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M89 31H231A2 2 0 0 1 233 33V95A2 2 0 0 1 231 97H89A2 2 0 0 1 87 95V33A2 2 0 0 1 89 31Z", fill = 0xFF1E1E1E, stroke = 0xFFCFCFCF)
    shape("M87 84L112 58L128 72L150 50L176 76L196 62L233 90V97H87Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF, strokeAlpha = 0.6f)
    shape("M198 45A7 7 0 1 0 212 45A7 7 0 1 0 198 45Z", fill = 0xFF7FC48A, fillAlpha = 0.35f, stroke = 0xFF7FC48A)
    shape("M153 66A7 7 0 1 0 167 66A7 7 0 1 0 153 66Z", stroke = 0xFF7FC48A)
    shape("M160 54V59M160 73V78M148 66H153M167 66H172", stroke = 0xFF7FC48A)
    shape("M95 90H128", stroke = 0xFFCFCFCF, strokeAlpha = 0.3f, width = 3f)
    shape("M95 90H114", stroke = 0xFF7FC48A, width = 3f)
    shape("M205 90H225", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f, width = 3f)
    shape("M154 110V128H166V110", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M132 134L138 128H182L188 134Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M126 137A34 4 0 1 0 194 137A34 4 0 1 0 126 137Z", fill = 0xFF000, fillAlpha = 0.35f)
    shape("M46 149A16 4 0 1 0 78 149A16 4 0 1 0 46 149Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M49 147A13 3.5 0 1 0 75 147A13 3.5 0 1 0 49 147Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M62 146V82", stroke = 0xFFCFCFCF, width = 3f)
    shape("M59 81A3 3 0 1 0 65 81A3 3 0 1 0 59 81Z", fill = 0xFFCFCFCF, stroke = 0xFFCFCFCF)
    shape("M44 108V94C44 70 80 70 80 94V108", stroke = 0xFFCFCFCF, width = 4f)
    shape("M47 90Q48 78 62 76", stroke = 0xFF7FC48A)
    shape("M42 94H43A6 6 0 0 1 49 100V114A6 6 0 0 1 43 120H42A6 6 0 0 1 36 114V100A6 6 0 0 1 42 94Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M81 94H82A6 6 0 0 1 88 100V114A6 6 0 0 1 82 120H81A6 6 0 0 1 75 114V100A6 6 0 0 1 81 94Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M42 100V114M82 100V114", stroke = 0xFF7FC48A, strokeAlpha = 0.7f)
    shape("M104 148L110 136H212L218 148Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M104 148H218V152Q218 154 216 154H106Q104 154 104 152Z", fill = 0xFF3A3A3A, stroke = 0xFFCFCFCF)
    shape("M105 153H217", stroke = 0xFF7FC48A)
    shape("M116 139H122M124.4 139H130.4M132.8 139H138.8M141.2 139H147.2M149.6 139H155.6M158 139H164M166.4 139H172.4M174.8 139H180.8M183.2 139H189.2M191.6 139H197.6M200 139H206", stroke = 0xFFCFCFCF, strokeAlpha = 0.55f, width = 2.6f, butt = true)
    shape("M113 142.5H119M121.4 142.5H127.4M129.8 142.5H135.8M138.2 142.5H144.2M146.6 142.5H152.6M155 142.5H161M163.4 142.5H169.4M171.8 142.5H177.8M180.2 142.5H186.2M188.6 142.5H194.6M197 142.5H203M205.4 142.5H209", stroke = 0xFFCFCFCF, strokeAlpha = 0.55f, width = 2.6f, butt = true)
    shape("M110 146H116M118.4 146H124.4M126.8 146H132.8M135.2 146H141.2M143.6 146H149.6M152 146H158M160.4 146H166.4M168.8 146H174.8M177.2 146H183.2M185.6 146H191.6M194 146H200M202.4 146H208.4M210.8 146H212", stroke = 0xFFCFCFCF, strokeAlpha = 0.55f, width = 2.6f, butt = true)
    shape("M124 149.5H198", stroke = 0xFFCFCFCF, strokeAlpha = 0.5f, width = 1.8f, butt = true)
    shape("M238 137Q238 127 222 129Q206 131 200 135", stroke = 0xFFCFCFCF, strokeAlpha = 0.6f, width = 1.6f)
    shape("M228 151A10 3 0 1 0 248 151A10 3 0 1 0 228 151Z", fill = 0xFF000, fillAlpha = 0.4f)
    shape("M230 148Q230 136 238 136Q246 136 246 148Q246 152 238 152Q230 152 230 148Z", fill = 0xFF2A2A2A, stroke = 0xFFCFCFCF)
    shape("M238 136V143M230 143H246", stroke = 0xFFCFCFCF, strokeAlpha = 0.7f, width = 1.6f)
    shape("M236.6 139.5A1.4 1.4 0 1 0 239.4 139.5A1.4 1.4 0 1 0 236.6 139.5Z", fill = 0xFF7FC48A)
}

