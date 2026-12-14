package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object BillType {
    const val TAX_INVOICE = "TAX_INVOICE"
    const val ABBREVIATED_TAX_INVOICE = "ABBREVIATED_TAX_INVOICE"
    const val PAN_INVOICE = "PAN_INVOICE"
    const val CREDIT_NOTE = "CREDIT_NOTE"
    const val DEBIT_NOTE = "DEBIT_NOTE"

    fun displayName(type: String): String = when (type) {
        TAX_INVOICE -> "Tax Invoice"
        ABBREVIATED_TAX_INVOICE -> "Abbreviated Tax Invoice"
        PAN_INVOICE -> "Invoice (PAN)"
        CREDIT_NOTE -> "Credit Note"
        DEBIT_NOTE -> "Debit Note"
        else -> type
    }

    fun nepaliLabel(type: String): String = when (type) {
        TAX_INVOICE -> "कर बीजक"
        ABBREVIATED_TAX_INVOICE -> "संक्षिप्त कर बीजक"
        PAN_INVOICE -> "बीजक (PAN)"
        CREDIT_NOTE -> "क्रेडिट नोट"
        DEBIT_NOTE -> "डेबिट नोट"
        else -> ""
    }
}

object BillStatus {
    const val DRAFT = "DRAFT"
    const val ISSUED = "ISSUED"
    const val CANCELLED = "CANCELLED"
}

object PartyType {
    const val CUSTOMER = "CUSTOMER"
    const val SUPPLIER = "SUPPLIER"
    const val BOTH = "BOTH"
}

object PaymentMethods {
    val ALL = listOf("Cash", "Bank transfer", "Cheque", "eSewa", "Khalti", "ConnectIPS", "Credit")
    val POS = listOf("Cash", "eSewa", "Khalti", "Card / Bank", "Credit")
}

@Entity(tableName = "organizations")
data class OrganizationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameNepali: String = "",
    val panVatNumber: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val isVatRegistered: Boolean = true,
    val incomeTaxRate: Double = 25.0,
    val invoiceTemplate: String = "Classic Grid",
    val mainColorHex: String = "#1E3A5F",
    val accentColorHex: String = "#64748B",
    val footerNote: String = "Thank you for your business.",
    val cbmsEnabled: Boolean = false,
    val cbmsUsername: String = "",
    val cbmsPassword: String = "",
    val cbmsServerUrl: String = "https://cbapi.ird.gov.np",
    val licenseKey: String = "",
    val trialStartedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "parties",
    indices = [Index("orgId")]
)
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val name: String,
    val type: String = PartyType.CUSTOMER,
    val pan: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val openingBalance: Double = 0.0, // Positive = customer owes you; Negative = you owe supplier
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "items",
    indices = [Index("orgId")]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val name: String,
    val skuBarcode: String = "",
    val hsCode: String = "",
    val unit: String = "Pcs",
    val salePrice: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val isVatApplicable: Boolean = true,
    val stockQty: Double = 0.0,
    val lowStockThreshold: Double = 5.0,
    val isService: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_movements",
    indices = [Index("orgId"), Index("itemId")]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val itemId: Long,
    val itemName: String,
    val deltaQty: Double,
    val balanceAfter: Double,
    val reason: String,
    val referenceNo: String = "",
    val bsDate: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bills",
    indices = [Index("orgId"), Index("partyId"), Index("billNumber")]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val billNumber: String = "", // Empty for drafts; assigned sequentially on issue
    val fiscalYear: String,
    val billType: String = BillType.TAX_INVOICE,
    val status: String = BillStatus.DRAFT,
    val originalBillId: Long? = null,
    val originalBillNumber: String = "",
    val partyId: Long? = null,
    val buyerNameSnapshot: String,
    val buyerPanSnapshot: String = "",
    val buyerAddressSnapshot: String = "",
    val bsDate: String,
    val adDate: String,
    val paymentMethod: String = "Cash",
    val subtotal: Double = 0.0,
    val discountTotal: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val nonTaxableAmount: Double = 0.0,
    val vatAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val notes: String = "",
    val issuedBy: String = "owner",
    val createdAt: Long = System.currentTimeMillis(),
    val issuedAt: Long? = null,
    val printCount: Int = 0,
    val firstPrintedAt: Long? = null,
    val firstPrintedBy: String = "",
    val cancelledAt: Long? = null,
    val cancelledBy: String = "",
    val cancelReason: String = "",
    val cbmsSynced: Boolean = false,
    val cbmsSyncStatus: String = "NOT_SENT", // NOT_SENT, QUEUED, SYNCED, ERROR
    val cbmsSyncMessage: String = "",
    val isRealtimeSync: Boolean = false
)

@Entity(
    tableName = "bill_lines",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("billId")]
)
data class BillLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val itemId: Long? = null,
    val description: String,
    val hsCode: String = "",
    val qty: Double,
    val unit: String = "Pcs",
    val rate: Double,
    val discountPercent: Double = 0.0,
    val vatPercent: Double = 13.0,
    val taxableAmount: Double,
    val vatAmount: Double,
    val lineTotal: Double,
    val purchasePriceAtSale: Double = 0.0
)

data class BillWithLines(
    @Embedded val bill: BillEntity,
    @Relation(parentColumn = "id", entityColumn = "billId")
    val lines: List<BillLineEntity>
)

@Entity(
    tableName = "purchases",
    indices = [Index("orgId"), Index("supplierId")]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val supplierId: Long? = null,
    val supplierNameSnapshot: String,
    val supplierPanSnapshot: String = "",
    val supplierBillNo: String,
    val bsDate: String,
    val adDate: String,
    val fiscalYear: String,
    val paymentMethod: String = "Not paid yet (credit)",
    val isImport: Boolean = false,
    val customsDeclarationNo: String = "",
    val customsDuty: Double = 0.0,
    val exciseDuty: Double = 0.0,
    val subtotal: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val nonTaxableAmount: Double = 0.0,
    val vatAmount: Double = 0.0,
    val tdsType: String = "None",
    val tdsRate: Double = 0.0,
    val tdsAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remarks: String = "",
    val status: String = "SAVED", // SAVED, CANCELLED
    val cancelReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_lines",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("purchaseId")]
)
data class PurchaseLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val itemId: Long? = null,
    val description: String,
    val qty: Double,
    val unit: String = "Pcs",
    val rate: Double,
    val discountPercent: Double = 0.0,
    val vatPercent: Double = 13.0,
    val taxableAmount: Double,
    val vatAmount: Double,
    val lineTotal: Double
)

data class PurchaseWithLines(
    @Embedded val purchase: PurchaseEntity,
    @Relation(parentColumn = "id", entityColumn = "purchaseId")
    val lines: List<PurchaseLineEntity>
)

@Entity(
    tableName = "payments",
    indices = [Index("orgId"), Index("billId"), Index("purchaseId"), Index("partyId")]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val billId: Long? = null,
    val purchaseId: Long? = null,
    val partyId: Long? = null,
    val partyName: String = "",
    val direction: String, // IN_FROM_CUSTOMER, OUT_TO_SUPPLIER
    val amount: Double,
    val tdsDeducted: Double = 0.0,
    val method: String = "Cash",
    val reference: String = "",
    val bsDate: String,
    val adDate: String,
    val isCancelled: Boolean = false,
    val cancelReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [Index("orgId")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val category: String,
    val paidTo: String,
    val supplierPan: String = "",
    val supplierBillNo: String = "",
    val bsDate: String,
    val adDate: String,
    val fiscalYear: String,
    val paymentMethod: String = "Cash",
    val amount: Double,
    val vatAmount: Double = 0.0,
    val isVatClaimable: Boolean = false,
    val tdsType: String = "None",
    val tdsAmount: Double = 0.0,
    val totalAmount: Double,
    val notes: String = "",
    val status: String = "SAVED", // SAVED, CANCELLED
    val cancelReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "employees",
    indices = [Index("orgId")]
)
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val name: String,
    val pan: String = "",
    val designation: String = "Staff",
    val monthlySalary: Double,
    val ssfEnabled: Boolean = true,
    val isMarried: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payroll_runs",
    indices = [Index("orgId"), Index("employeeId")]
)
data class PayrollRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val employeeId: Long,
    val employeeName: String,
    val bsMonthKey: String, // e.g. "2083-08"
    val bsMonthLabel: String, // e.g. "Mangsir 2083"
    val bsDate: String,
    val grossSalary: Double,
    val ssfDeduction: Double,
    val taxableSalary: Double,
    val salaryTds: Double,
    val netPayable: Double,
    val isPaid: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tax_deposits",
    indices = [Index("orgId")]
)
data class TaxDepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val taxType: String, // VAT, TDS, ADVANCE_INCOME_TAX
    val bsPeriod: String, // e.g. "2083-08" or "Poush Installment"
    val amount: Double,
    val bsDate: String,
    val voucherRef: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_entries",
    indices = [Index("orgId")]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val bsDate: String,
    val adDate: String,
    val fiscalYear: String,
    val sourceType: String, // BILL, CANCEL_BILL, CREDIT_NOTE, DEBIT_NOTE, PURCHASE, PAYMENT, EXPENSE, PAYROLL, TAX_DEPOSIT
    val sourceId: Long,
    val narration: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_lines",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("entryId"), Index("accountCode")]
)
data class JournalLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val accountCode: String,
    val accountName: String,
    val accountType: String, // Asset, Liability, Equity, Revenue, Expense
    val debit: Double = 0.0,
    val credit: Double = 0.0
)

data class JournalWithLines(
    @Embedded val entry: JournalEntryEntity,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val lines: List<JournalLineEntity>
)

/**
 * Append-only audit trail required by IRD Procedure 6(ग) and 6(ञ).
 */
@Entity(
    tableName = "activity_logs",
    indices = [Index("orgId")]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orgId: Long,
    val timestampMs: Long = System.currentTimeMillis(),
    val bsDate: String,
    val user: String = "owner",
    val action: String,
    val recordLabel: String,
    val details: String
)
