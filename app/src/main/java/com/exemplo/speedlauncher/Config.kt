package com.exemplo.speedlauncher

import android.content.Context

data class Config(
    val limiteKmh: Float,
    val paradoKmh: Float,
    val paradoSeg: Long,
    val pacote: String
) {
    companion object {
        const val PADRAO_LIMITE = 40
        const val PADRAO_PARADO_KMH = 5
        const val PADRAO_PARADO_SEG = 120
        const val PADRAO_PACOTE = "com.vialsoft.radarbot_free&hl=pt_BR"

        private const val PREFS = "config"

        fun carregar(ctx: Context): Config {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return Config(
                limiteKmh = p.getInt("limite", PADRAO_LIMITE).toFloat(),
                paradoKmh = p.getInt("parado_kmh", PADRAO_PARADO_KMH).toFloat(),
                paradoSeg = p.getInt("parado_seg", PADRAO_PARADO_SEG).toLong(),
                pacote = p.getString("pacote", PADRAO_PACOTE) ?: PADRAO_PACOTE
            )
        }

        fun salvar(
            ctx: Context,
            limite: Int,
            paradoKmh: Int,
            paradoSeg: Int,
            pacote: String
        ) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("limite", limite)
                .putInt("parado_kmh", paradoKmh)
                .putInt("parado_seg", paradoSeg)
                .putString("pacote", pacote)
                .apply()
        }
    }
}
