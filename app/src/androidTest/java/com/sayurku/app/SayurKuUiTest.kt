package com.sayurku.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SayurKuUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `menambah barang baru melalui form dan menampilkan pada daftar stok`() {
        composeTestRule.onNodeWithText("Stok").performClick()
        composeTestRule.onNodeWithContentDescription("Tambah Barang").performClick()

        composeTestRule.onNodeWithText("Nama Barang * (contoh: Bayam)")
            .performTextInput("Selada Air")
        composeTestRule.onNodeWithText("Stok Awal *")
            .performTextInput("25")
        composeTestRule.onNodeWithText("Harga Jual Satuan (Rp) *")
            .performTextInput("4000")

        composeTestRule.onNodeWithText("Simpan Barang").performScrollTo().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Selada Air").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Selada Air").assertIsDisplayed()
    }

    @Test
    fun `membuat pesanan, mengubah jumlah, menyimpan dan menampilkan struk`() {
        composeTestRule.onNodeWithText("Pesanan").performClick()
        composeTestRule.onNodeWithContentDescription("Buat Pesanan").performClick()

        composeTestRule.onNodeWithText("Nama Pelanggan (contoh: Budi)")
            .performTextInput("Rina")

        composeTestRule.onNodeWithText("TAMBAH BARANG").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Bayam").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onAllNodesWithText("Bayam").fetchSemanticsNodes().let {
            composeTestRule.onAllNodesWithText("Bayam")[0].performClick()
        }

        // Ubah jumlah menggunakan tombol tambah
        composeTestRule.onNodeWithContentDescription("Tambah jumlah").performClick()

        composeTestRule.onNodeWithText("Simpan Pesanan").performScrollTo().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Struk Digital").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Struk Digital").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pelanggan: Rina").assertIsDisplayed()
    }

    @Test
    fun `membuka menu backup dan restore dari pintasan beranda`() {
        composeTestRule.onNodeWithText("Backup Data").performClick()
        composeTestRule.onNodeWithText("Backup Manual Sekarang").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pilih File Backup & Restore").assertIsDisplayed()
    }
}
