package com.lorenziinfo.lifeleveling.data

// Acessibilidade: tamanho do texto, contraste, animações, toque, daltonismo e espaçamento.

val Game.a11y: Accessibility get() = data.settings.a11y

fun Game.setA11y(a: Accessibility) = update { d ->
    d.copy(settings = d.settings.copy(a11y = a.copy(fontScale = a.fontScale.coerceIn(0.85f, 2f))))
}

/** Tamanhos de texto oferecidos. */
val FONT_SCALES = listOf(1f to "Normal", 1.15f to "Grande", 1.3f to "Maior", 1.5f to "Muito grande", 1.75f to "Enorme", 2f to "Máximo")
