package com.beniago.app.domain.calculator

import com.beniago.app.data.db.CashAccountEntity
import com.beniago.app.data.db.DebtPaymentEntity
import com.beniago.app.data.db.DebtReceivableEntity
import com.beniago.app.data.db.DebtStatus
import com.beniago.app.data.db.DebtType
import com.beniago.app.data.db.ProductEntity
import com.beniago.app.data.db.RecipeEntity
import com.beniago.app.data.db.RecipeItemEntity
import com.beniago.app.data.db.ShiftEntity
import com.beniago.app.data.db.TransactionEntity
import com.beniago.app.data.db.TransactionPaymentEntity
import com.beniago.app.data.db.TransactionStatus
import com.beniago.app.data.db.TransactionType
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

data class FinancialSummary(
    val totalCashBalance: Long,
    val salesRevenue: Long,
    val otherIncome: Long,
    val totalHpp: Long,
    val grossProfit: Long,
    val operatingExpense: Long,
    val netProfit: Long,
    val ownerCapitalIn: Long,
    val ownerDrawingsOut: Long,
    val stockPurchases: Long,
    val totalCashIn: Long,
    val totalCashOut: Long,
    val transactionCount: Int,
    val totalInventoryValue: Long,
    val totalReceivablesRemaining: Long,
    val totalPayablesRemaining: Long
)

object FinancialCalculator {

    private val rupiahLocale = Locale("id", "ID")

    fun formatRupiah(amount: Long, currencyCode: String = "IDR"): String {
        val formatter = NumberFormat.getNumberInstance(rupiahLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        val prefix = if (currencyCode == "IDR") "Rp" else "$currencyCode "
        return if (amount < 0) {
            "-$prefix${formatter.format(-amount)}"
        } else {
            "$prefix${formatter.format(amount)}"
        }
    }

    /**
     * Rumus HPP Rata-Rata Tertimbang (Weighted Average Cost) saat pembelian stok masuk:
     * HPP Baru = ((Stok Lama * HPP Lama) + (Stok Masuk * Harga Beli Baru)) / (Stok Lama + Stok Masuk)
     */
    fun calculateWeightedAverageCost(
        currentStock: Double,
        currentAvgCost: Long,
        incomingQty: Double,
        incomingUnitCost: Long
    ): Long {
        if (incomingQty <= 0.0) return currentAvgCost
        if (currentStock <= 0.0) return incomingUnitCost

        val oldValuation = currentStock * currentAvgCost.toDouble()
        val incomingValuation = incomingQty * incomingUnitCost.toDouble()
        val totalQty = currentStock + incomingQty

        return ((oldValuation + incomingValuation) / totalQty).roundToLong()
    }

    /**
     * Rumus HPP Resep per 1 unit hasil produksi dengan memperhitungkan persentase susut (waste_percentage).
     */
    fun calculateRecipeUnitHpp(
        recipe: RecipeEntity,
        recipeItems: List<RecipeItemEntity>,
        productMap: Map<String, ProductEntity>
    ): Long {
        if (recipe.outputQuantity <= 0.0 || recipeItems.isEmpty()) return 0L

        var totalBatchCost = 0.0
        for (item in recipeItems) {
            val component = productMap[item.componentProductId] ?: continue
            val componentUnitCost = when (component.hppMethod) {
                "MANUAL" -> component.manualHpp
                else -> if (component.averageCost > 0L) component.averageCost else component.manualHpp
            }
            val safeWaste = item.wastePercentage.coerceIn(0.0, 99.0)
            val grossRequiredQty = item.quantity * (1.0 + (safeWaste / 100.0))
            totalBatchCost += grossRequiredQty * componentUnitCost.toDouble()
        }

        return (totalBatchCost / recipe.outputQuantity).roundToLong()
    }

    /**
     * Hitung saldo terkini satu akun kas berdasarkan saldo pembuka + seluruh aliran kas masuk - keluar.
     */
    fun calculateAccountBalance(
        account: CashAccountEntity,
        completedTransactions: Map<String, TransactionEntity>,
        allPayments: List<TransactionPaymentEntity>,
        debtMap: Map<String, DebtReceivableEntity>,
        debtPayments: List<DebtPaymentEntity>
    ): Long {
        var balance = account.openingBalance

        for (payment in allPayments) {
            if (payment.cashAccountId != account.id) continue
            val tx = completedTransactions[payment.transactionId] ?: continue
            if (tx.status != TransactionStatus.COMPLETED.name || tx.deletedAt != null) continue

            when (TransactionType.fromName(tx.transactionType)) {
                TransactionType.SALE,
                TransactionType.OTHER_INCOME,
                TransactionType.OWNER_IN -> {
                    balance += payment.amount
                }
                TransactionType.PURCHASE,
                TransactionType.EXPENSE,
                TransactionType.OWNER_OUT,
                TransactionType.REFUND -> {
                    balance -= payment.amount
                }
                TransactionType.TRANSFER -> {
                    if (payment.notes == "TRANSFER_IN") {
                        balance += payment.amount
                    } else if (payment.notes == "TRANSFER_OUT") {
                        balance -= payment.amount
                    }
                }
                TransactionType.STOCK_ADJUSTMENT,
                TransactionType.WASTE -> Unit
            }
        }

        for (dp in debtPayments) {
            if (dp.cashAccountId != account.id) continue
            val debt = debtMap[dp.debtId] ?: continue
            if (debt.debtType == DebtType.RECEIVABLE.name) {
                balance += dp.amount
            } else if (debt.debtType == DebtType.PAYABLE.name) {
                balance -= dp.amount
            }
        }

        return balance
    }

    /**
     * Hitung saldo kas yang seharusnya ada pada akhir shift.
     */
    fun calculateShiftExpectedCash(
        shift: ShiftEntity,
        shiftTransactions: List<TransactionEntity>,
        paymentsByTxId: Map<String, List<TransactionPaymentEntity>>
    ): Long {
        var expected = shift.openingCash

        for (tx in shiftTransactions) {
            if (tx.status != TransactionStatus.COMPLETED.name || tx.deletedAt != null) continue
            val paidSum = paymentsByTxId[tx.id]?.sumOf { it.amount } ?: 0L
            when (TransactionType.fromName(tx.transactionType)) {
                TransactionType.SALE,
                TransactionType.OTHER_INCOME,
                TransactionType.OWNER_IN -> expected += paidSum

                TransactionType.PURCHASE,
                TransactionType.EXPENSE,
                TransactionType.OWNER_OUT,
                TransactionType.REFUND -> expected -= paidSum

                else -> Unit
            }
        }

        return expected
    }

    /**
     * Ringkasan Keuangan Terpadu untuk Dashboard dan Laporan Periode.
     * Memisahkan secara tegas: Pendapatan Penjualan, HPP, Biaya Operasional, Modal, Prive,
     * Pembelian Stok, Pemindahan Kas, serta Utang/Piutang belum lunas.
     */
    fun calculateFinancialSummary(
        accounts: List<CashAccountEntity>,
        allTransactions: List<TransactionEntity>,
        periodTransactions: List<TransactionEntity>,
        allPayments: List<TransactionPaymentEntity>,
        products: List<ProductEntity>,
        debts: List<DebtReceivableEntity>,
        debtPayments: List<DebtPaymentEntity>,
        periodStart: Long,
        periodEnd: Long
    ): FinancialSummary {
        val validAllTxMap = allTransactions
            .filter { it.status == TransactionStatus.COMPLETED.name && it.deletedAt == null }
            .associateBy { it.id }

        val validPeriodTx = periodTransactions
            .filter { it.status == TransactionStatus.COMPLETED.name && it.deletedAt == null }

        val debtMap = debts.associateBy { it.id }

        val totalCashBalance = accounts.filter { it.isActive }.sumOf { acc ->
            calculateAccountBalance(acc, validAllTxMap, allPayments, debtMap, debtPayments)
        }

        var salesRevenue = 0L
        var otherIncome = 0L
        var totalHpp = 0L
        var operatingExpense = 0L
        var ownerCapitalIn = 0L
        var ownerDrawingsOut = 0L
        var stockPurchases = 0L
        var totalCashIn = 0L
        var totalCashOut = 0L

        val paymentsByTx = allPayments.groupBy { it.transactionId }

        for (tx in validPeriodTx) {
            val paidAmount = paymentsByTx[tx.id]?.sumOf { it.amount } ?: 0L
            when (TransactionType.fromName(tx.transactionType)) {
                TransactionType.SALE -> {
                    salesRevenue += tx.grandTotal
                    totalHpp += tx.totalHpp
                    totalCashIn += paidAmount
                }
                TransactionType.REFUND -> {
                    salesRevenue -= tx.grandTotal
                    totalHpp -= tx.totalHpp
                    totalCashOut += paidAmount
                }
                TransactionType.OTHER_INCOME -> {
                    otherIncome += tx.grandTotal
                    totalCashIn += paidAmount
                }
                TransactionType.EXPENSE -> {
                    operatingExpense += tx.grandTotal
                    totalCashOut += paidAmount
                }
                TransactionType.PURCHASE -> {
                    stockPurchases += tx.grandTotal
                    totalCashOut += paidAmount
                }
                TransactionType.OWNER_IN -> {
                    ownerCapitalIn += tx.grandTotal
                    totalCashIn += paidAmount
                }
                TransactionType.OWNER_OUT -> {
                    ownerDrawingsOut += tx.grandTotal
                    totalCashOut += paidAmount
                }
                TransactionType.TRANSFER -> {
                    // Pemindahan kas antar akun tidak mengubah total uang usaha
                }
                TransactionType.WASTE -> {
                    // Barang rusak dicatat sebagai kerugian HPP/persediaan, bukan arus kas keluar
                    totalHpp += tx.totalHpp
                }
                TransactionType.STOCK_ADJUSTMENT -> Unit
            }
        }

        // Arus kas dari cicilan utang/piutang pada periode terpilih
        for (dp in debtPayments) {
            if (dp.paymentDate in periodStart..periodEnd) {
                val debt = debtMap[dp.debtId] ?: continue
                if (debt.debtType == DebtType.RECEIVABLE.name) {
                    totalCashIn += dp.amount
                } else if (debt.debtType == DebtType.PAYABLE.name) {
                    totalCashOut += dp.amount
                }
            }
        }

        val grossProfit = salesRevenue - totalHpp
        val netProfit = (grossProfit + otherIncome) - operatingExpense

        val totalInventoryValue = products
            .filter { it.isActive && it.trackStock && it.currentStock > 0.0 }
            .sumOf { prod ->
                val unitCost = if (prod.hppMethod == HppMethod.MANUAL.name) prod.manualHpp else prod.averageCost
                (prod.currentStock * unitCost.toDouble()).roundToLong()
            }

        val totalReceivablesRemaining = debts
            .filter { it.debtType == DebtType.RECEIVABLE.name && it.status != DebtStatus.PAID.name }
            .sumOf { max(0L, it.remainingAmount) }

        val totalPayablesRemaining = debts
            .filter { it.debtType == DebtType.PAYABLE.name && it.status != DebtStatus.PAID.name }
            .sumOf { max(0L, it.remainingAmount) }

        return FinancialSummary(
            totalCashBalance = totalCashBalance,
            salesRevenue = salesRevenue,
            otherIncome = otherIncome,
            totalHpp = totalHpp,
            grossProfit = grossProfit,
            operatingExpense = operatingExpense,
            netProfit = netProfit,
            ownerCapitalIn = ownerCapitalIn,
            ownerDrawingsOut = ownerDrawingsOut,
            stockPurchases = stockPurchases,
            totalCashIn = totalCashIn,
            totalCashOut = totalCashOut,
            transactionCount = validPeriodTx.size,
            totalInventoryValue = totalInventoryValue,
            totalReceivablesRemaining = totalReceivablesRemaining,
            totalPayablesRemaining = totalPayablesRemaining
        )
    }
}
