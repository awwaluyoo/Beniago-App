package com.beniago.app.data.db

enum class TransactionType(val label: String) {
    SALE("Penjualan"),
    PURCHASE("Pembelian Stok"),
    EXPENSE("Pengeluaran Operasional"),
    OTHER_INCOME("Pendapatan Lain"),
    OWNER_IN("Tambahan Modal"),
    OWNER_OUT("Pengambilan Pemilik"),
    STOCK_ADJUSTMENT("Penyesuaian Stok"),
    WASTE("Barang Rusak / Terbuang"),
    TRANSFER("Pemindahan Kas"),
    REFUND("Pengembalian Dana");

    companion object {
        fun fromName(value: String): TransactionType =
            entries.firstOrNull { it.name == value } ?: SALE
    }
}

enum class TransactionStatus {
    COMPLETED,
    VOIDED
}

enum class ProductType(val label: String) {
    GOODS("Barang Dagang"),
    RAW_MATERIAL("Bahan Baku"),
    FINISHED_GOOD("Produk Produksi / Resep"),
    SERVICE("Jasa");

    companion object {
        fun fromName(value: String): ProductType =
            entries.firstOrNull { it.name == value } ?: GOODS
    }
}

enum class HppMethod(val label: String) {
    AUTO_AVERAGE("Otomatis (Rata-rata Tertimbang)"),
    AUTO_RECIPE("Otomatis (Berdasarkan Resep)"),
    MANUAL("HPP Manual");

    companion object {
        fun fromName(value: String): HppMethod =
            entries.firstOrNull { it.name == value } ?: AUTO_AVERAGE
    }
}

enum class StockMovementType(val label: String) {
    OPENING("Stok Awal"),
    PURCHASE_IN("Pembelian Masuk"),
    SALE_OUT("Penjualan Keluar"),
    RECIPE_OUT("Pemakaian Bahan Resep"),
    PRODUCTION_IN("Hasil Produksi"),
    WASTE_OUT("Barang Rusak / Terbuang"),
    REFUND_IN("Retur Penjualan Masuk"),
    REFUND_OUT("Retur Pembelian Keluar"),
    ADJUSTMENT_IN("Penyesuaian Tambah"),
    ADJUSTMENT_OUT("Penyesuaian Kurang"),
    VOID_REVERSAL("Pembatalan Transaksi")
}

enum class DebtType(val label: String) {
    PAYABLE("Utang Usaha"),
    RECEIVABLE("Piutang Pelanggan")
}

enum class DueType(val label: String) {
    DAILY("Tempo Harian"),
    MONTHLY("Tempo Bulanan")
}

enum class DebtStatus(val label: String) {
    UNPAID("Belum Lunas"),
    PARTIAL("Cicilan Sebagian"),
    PAID("Lunas")
}

enum class ShiftStatus {
    OPEN,
    CLOSED
}

enum class PartyType(val label: String) {
    CUSTOMER("Pelanggan"),
    SUPPLIER("Pemasok"),
    OTHER("Lainnya")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Mengikuti Tema HP"),
    LIGHT("Tema Terang"),
    DARK("Tema Gelap")
}

enum class FontScaleMode(val label: String, val scale: Float) {
    NORMAL("Ukuran Tulisan Normal", 1.0f),
    LARGE("Ukuran Tulisan Besar", 1.18f)
}

enum class ReportPeriodType(val label: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan"),
    YEARLY("Tahunan"),
    CUSTOM("Rentang Tanggal")
}
