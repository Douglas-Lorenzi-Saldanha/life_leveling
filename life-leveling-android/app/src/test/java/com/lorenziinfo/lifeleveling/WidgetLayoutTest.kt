package com.lorenziinfo.lifeleveling

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Widgets (RemoteViews) só aceitam uma lista fechada de componentes. Com qualquer outro,
 * até um <View> simples, a tela inicial mostra "Não é possível carregar o widget".
 */
class WidgetLayoutTest {
    private val aceitos = setOf(
        "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout",
        "TextView", "ImageView", "ImageButton", "Button", "ProgressBar", "Chronometer",
        "ViewFlipper", "ListView", "GridView", "StackView", "AdapterViewFlipper", "ViewStub"
    )

    @Test
    fun widgetsSoUsamComponentesAceitos() {
        val arquivos = File("src/main/res/layout").listFiles { f -> f.name.startsWith("widget_") }.orEmpty()
        assertTrue("Nenhum layout de widget encontrado", arquivos.isNotEmpty())
        arquivos.forEach { f ->
            val nos = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).getElementsByTagName("*")
            for (i in 0 until nos.length) {
                val tag = nos.item(i).nodeName
                assertTrue("${f.name}: <$tag> não funciona em widget", tag in aceitos)
            }
        }
    }
}
