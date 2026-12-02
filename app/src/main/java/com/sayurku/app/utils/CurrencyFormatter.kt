package com.sayurku.app.utils

import java.text.NumberFormat
import java.util.Locale

object CurrencyFormatter {
    private val indonesiaLocale = Locale("id", "ID")

    fun formatRupiah(amount: Long): String {
        val safeAmount = if (amount < 0L) 0L else amount
        val formatter = NumberFormat.getCurrencyInstance(indonesiaLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return formatter.format(safeAmount).replace("Rp", "Rp")
    }
}
