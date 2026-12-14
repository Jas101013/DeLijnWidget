package be.jasper.delijnwidget.data

import android.graphics.Color

object DelijnColors {
    private val hexByCode = mapOf(
        "TU" to "0099AA",
        "RZ" to "FF88AA",
        "OR" to "EE8822",
        "RO" to "BB0022",
        "PA" to "991199",
        "MA" to "DD0077",
        "LB" to "AACCEE",
        "GE" to "FFCC11",
        "GR" to "229922",
        "MU" to "77CCAA",
        "KA" to "995511",
        "BL" to "1199DD",
        "ZA" to "FFCCAA",
        "BO" to "771133",
        "KI" to "444411",
        "DB" to "0044BB",
        "LG" to "BBDD00",
        "PE" to "005555",
        "ST" to "8899AA",
        "WI" to "FFFFFF",
        "GD" to "FFDD00",
        "ZW" to "000000",
        "CR" to "C5AA77",
        "BD" to "000099"
    )

    fun parse(code: String?): Int {
        val hex = hexByCode[code?.uppercase()] ?: "1199DD"
        return Color.parseColor("#$hex")
    }
}
