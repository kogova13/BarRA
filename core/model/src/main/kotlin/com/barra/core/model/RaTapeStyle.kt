package com.barra.core.model

/**
 * Visual style for the RA screen left/right tapes (floor column + altitude limb).
 *
 * [AVIATION] — historical cockpit-inspired look (glow band, fading towards edges,
 * smoothly-lit floor cells, gradient tape background). Default.
 *
 * [ENGINEERING] — schematic building-facade look (strict clipping, no alpha fade,
 * crisp rectangular floor cells stacked like bricks, monospace labels, engineering
 * tick marks on the altitude ruler). Closer to a technical drawing of the building.
 *
 * Switched via a toolbar pill on the RA screen (airplane ↔ hard hat).
 */
enum class RaTapeStyle {
    AVIATION,
    ENGINEERING,
}
