package com.sayurku.app.ui.receipts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sayurku.app.domain.model.ReceiptData
import com.sayurku.app.utils.CurrencyFormatter

@Composable
fun ReceiptPreviewCard(
    receipt: ReceiptData,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White,
            contentColor = Color(0xFF181D19)
        ),
        border = BorderStroke(1.dp, Color(0xFFD8E2DA)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = receipt.storeProfile.storeName.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF143D20),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (receipt.storeProfile.tagline.isNotBlank()) {
                Text(
                    text = receipt.storeProfile.tagline.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF2E5E3B),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (receipt.storeProfile.address.isNotBlank()) {
                Text(
                    text = receipt.storeProfile.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4D574F),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (receipt.storeProfile.whatsapp.isNotBlank()) {
                Text(
                    text = "WA: ${receipt.storeProfile.whatsapp}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4D574F),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = Color(0xFFCBD5CD))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "No: ${receipt.orderNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = receipt.dateText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4D574F)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pelanggan: ${receipt.customerName}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = receipt.orderStatusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF1F7A3B),
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = Color(0xFFCBD5CD))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Barang",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            receipt.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${item.quantityText} • ${item.priceText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4D574F)
                        )
                    }
                    Text(
                        text = item.subtotalText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFCBD5CD))

            SummaryRow(label = "Subtotal", value = CurrencyFormatter.formatRupiah(receipt.subtotal))
            SummaryRow(label = "Diskon", value = "- ${CurrencyFormatter.formatRupiah(receipt.discountAmount)}")
            SummaryRow(
                label = "TOTAL",
                value = CurrencyFormatter.formatRupiah(receipt.totalAmount),
                isBold = true,
                valueColor = Color(0xFF1F7A3B)
            )
            SummaryRow(
                label = "Bayar (${receipt.paymentStatusLabel})",
                value = CurrencyFormatter.formatRupiah(receipt.paidAmount)
            )
            SummaryRow(
                label = "Sisa Tagihan",
                value = CurrencyFormatter.formatRupiah(receipt.remainingAmount),
                isBold = true
            )

            if (receipt.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${receipt.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4D574F)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = receipt.storeProfile.thankYouMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    isBold: Boolean = false,
    valueColor: Color = Color(0xFF181D19)
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (isBold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (isBold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
