package com.lorenziinfo.lifeleveling.ui

import androidx.compose.ui.graphics.Color

/**
 * Temas inspirados nas cores e no clima de Solo Leveling
 * (sem arte, logos ou personagens da obra).
 */
enum class AppTheme(
    val label: String,
    val description: String,
    val bg: Color,
    val panel: Color,
    val panelDark: Color,
    val accent: Color,
    val accentDim: Color,
    val text: Color,
    val muted: Color,
    val highlight: Color,
    val secondary: Color
) {
    SISTEMA(
        "Sistema", "A janela azul clássica do Sistema (anime)",
        Color(0xFF05070F), Color(0xFF0B1324), Color(0xFF070C18),
        Color(0xFF3DA9FC), Color(0xFF1C4E7A), Color(0xFFE6F1FF), Color(0xFF7C8BA1),
        Color(0xFFFFD166), Color(0xFFA78BFA)
    ),
    MONARCA(
        "Monarca das Sombras", "Preto profundo e roxo sombrio",
        Color(0xFF050308), Color(0xFF120B1F), Color(0xFF0A0612),
        Color(0xFF9D6BFF), Color(0xFF3E2470), Color(0xFFEDE4FF), Color(0xFF8A7CA8),
        Color(0xFFC9A7FF), Color(0xFF5BC0EB)
    ),
    PORTAL_VERMELHO(
        "Portal Vermelho", "Alerta de dungeon instável: vermelho e brasa",
        Color(0xFF0A0405), Color(0xFF1C0A0C), Color(0xFF120607),
        Color(0xFFFF4D5E), Color(0xFF6E1B24), Color(0xFFFFE8EA), Color(0xFFA88088),
        Color(0xFFFFB347), Color(0xFFFF7AA2)
    ),
    MANHWA(
        "Manhwa", "Tons frios de ciano, como as páginas coloridas do webtoon",
        Color(0xFF03090C), Color(0xFF0A1B22), Color(0xFF061217),
        Color(0xFF4FE3E8), Color(0xFF145A63), Color(0xFFE3FBFF), Color(0xFF75A2AA),
        Color(0xFFFFE36E), Color(0xFF8AB4FF)
    ),
    RANK_S(
        "Rank S", "Dourado sobre preto: o topo dos caçadores",
        Color(0xFF070604), Color(0xFF171209), Color(0xFF0E0B05),
        Color(0xFFF5C542), Color(0xFF6B5418), Color(0xFFFFF6DE), Color(0xFFA89A78),
        Color(0xFFFFFFFF), Color(0xFFFF9F43)
    ),
    RANK_E(
        "Rank E", "Cinza e minimalista: o começo da jornada",
        Color(0xFF0B0C0E), Color(0xFF16181C), Color(0xFF101114),
        Color(0xFFB8C1CC), Color(0xFF454B55), Color(0xFFF1F3F5), Color(0xFF7D848F),
        Color(0xFFE2C275), Color(0xFF9FA8DA)
    );

    companion object {
        fun from(name: String): AppTheme = entries.firstOrNull { it.name == name } ?: SISTEMA
    }
}
