package com.example.data

import androidx.room.withTransaction
import com.example.core.BsCalendar
import com.example.core.Formatters
import com.example.core.Formatters.round2
import kotlinx.coroutines.flow.Flow

data class LineDraft(
    val itemId: Long? = null,
    val description: String = "",
    val hsCode: String = "",
    val qty: Double = 1.0,
    val unit: String = "Pcs",
    val rate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val vatPercent: Double = 13.0,
    val isService: Boolean = false,
    val purchasePrice: Double = 0.0
) {
    val gross: Double get() = round2(qty * rate)
    val discountAmount: Double get() = round2(gross * (discountPercent / 100.0))
    val netAmount: Double get() = round2(gross - discountAmount)
    val taxableAmount: Double get() = if (vatPercent > 0.0) netAmount else 0.0
    val nonTaxableAmount: Double get() = if (vatPercent <= 0.0) netAmount else 0.0
    val vatAmount: Double get() = if (vatPercent > 0.0) round2(netAmount * vatPercent / 100.0) else 0.0
    val lineTotal: Double get() = round2(netAmount + vatAmount)
}

class BillingRepository(private val db: AppDatabase) {

    private val orgDao = db.organizationDao()
    private val partyDao = db.partyDao()
    private val itemDao = db.itemDao()
    private val billDao = db.billDao()
    private val purchaseDao = db.purchaseDao()
    private val paymentDao = db.paymentDao()
    private val expenseDao = db.expenseDao()
    private val payrollDao = db.payrollDao()
    private val taxDepositDao = db.taxDepositDao()
    private val journalDao = db.journalDao()
    private val logDao = db.activityLogDao()

    fun observeOrganizations(): Flow<List<OrganizationEntity>> = orgDao.observeAll()
    fun observeParties(orgId: Long): Flow<List<PartyEntity>> = partyDao.observeActive(orgId)
    fun observeAllParties(orgId: Long): Flow<List<PartyEntity>> = partyDao.observeAll(orgId)
    fun observeItems(orgId: Long): Flow<List<ItemEntity>> = itemDao.observeActive(orgId)
    fun observeAllItems(orgId: Long): Flow<List<ItemEntity>> = itemDao.observeAll(orgId)
    fun observeStockMovements(orgId: Long): Flow<List<StockMovementEntity>> = itemDao.observeMovements(orgId)
    fun observeBills(orgId: Long): Flow<List<BillWithLines>> = billDao.observeAllWithLines(orgId)
    fun observePurchases(orgId: Long): Flow<List<PurchaseWithLines>> = purchaseDao.observeAllWithLines(orgId)
    fun observePayments(orgId: Long): Flow<List<PaymentEntity>> = paymentDao.observeAll(orgId)
    fun observeExpenses(orgId: Long): Flow<List<ExpenseEntity>> = expenseDao.observeAll(orgId)
    fun observeEmployees(orgId: Long): Flow<List<EmployeeEntity>> = payrollDao.observeEmployees(orgId)
    fun observePayrollRuns(orgId: Long): Flow<List<PayrollRunEntity>> = payrollDao.observePayrollRuns(orgId)
    fun observeTaxDeposits(orgId: Long): Flow<List<TaxDepositEntity>> = taxDepositDao.observeAll(orgId)
    fun observeJournals(orgId: Long): Flow<List<JournalWithLines>> = journalDao.observeAllWithLines(orgId)
    fun observeActivityLogs(orgId: Long): Flow<List<ActivityLogEntity>> = logDao.observeAll(orgId)

    suspend fun getOrganization(id: Long): OrganizationEntity? = orgDao.getById(id)

    suspend fun createOrganization(
        name: String,
        nameNepali: String,
        panVatNumber: String,
        phone: String,
        email: String,
        address: String,
        isVatRegistered: Boolean
    ): Result<OrganizationEntity> {
        if (name.isBlank()) return Result.failure(IllegalArgumentException("Business name is required."))
        if (!Formatters.isValidPan(panVatNumber)) {
            return Result.failure(IllegalArgumentException("PAN / VAT number must be exactly 9 digits."))
        }
        val entity = OrganizationEntity(
            name = name.trim(),
            nameNepali = nameNepali.trim(),
            panVatNumber = panVatNumber.trim(),
            phone = phone.trim(),
            email = email.trim(),
            address = address.trim(),
            isVatRegistered = isVatRegistered
        )
        val id = db.withTransaction {
            val newId = orgDao.insert(entity)
            log(
                orgId = newId,
                bsDate = BsCalendar.todayBsIso(),
                action = "CREATE",
                recordLabel = "Organization",
                details = "Created organization ${entity.name} (PAN: ${entity.panVatNumber}, VAT: $isVatRegistered)"
            )
            newId
        }
        return Result.success(entity.copy(id = id))
    }

    suspend fun updateOrganization(org: OrganizationEntity, actionDetails: String = "Updated settings") {
        db.withTransaction {
            orgDao.update(org)
            log(org.id, BsCalendar.todayBsIso(), "SETTINGS", "Settings", actionDetails)
        }
    }

    suspend fun saveParty(party: PartyEntity): Result<Long> {
        if (party.name.isBlank()) return Result.failure(IllegalArgumentException("Party name is required."))
        if (party.pan.isNotBlank() && !Formatters.isValidPan(party.pan)) {
            return Result.failure(IllegalArgumentException("Party PAN must be 9 digits if provided."))
        }
        val id = db.withTransaction {
            val isNew = party.id == 0L
            val savedId = partyDao.insert(party)
            log(
                party.orgId,
                BsCalendar.todayBsIso(),
                if (isNew) "CREATE" else "UPDATE",
                "Party #$savedId",
                "${party.name} (${party.type})"
            )
            savedId
        }
        return Result.success(id)
    }

    suspend fun archiveParty(orgId: Long, party: PartyEntity) {
        db.withTransaction {
            partyDao.archive(party.id)
            log(orgId, BsCalendar.todayBsIso(), "ARCHIVE", "Party #${party.id}", "Archived ${party.name} (history preserved)")
        }
    }

    suspend fun saveItem(item: ItemEntity): Result<Long> {
        if (item.name.isBlank()) return Result.failure(IllegalArgumentException("Item name is required."))
        val id = db.withTransaction {
            val isNew = item.id == 0L
            val savedId = itemDao.insert(item)
            if (isNew && !item.isService && item.stockQty != 0.0) {
                itemDao.insertMovement(
                    StockMovementEntity(
                        orgId = item.orgId,
                        itemId = savedId,
                        itemName = item.name,
                        deltaQty = item.stockQty,
                        balanceAfter = item.stockQty,
                        reason = "Opening stock",
                        referenceNo = "OPEN",
                        bsDate = BsCalendar.todayBsIso()
                    )
                )
            }
            log(
                item.orgId,
                BsCalendar.todayBsIso(),
                if (isNew) "CREATE" else "UPDATE",
                "Item #$savedId",
                "${item.name} (${if (item.isService) "Service" else "Stock: ${item.stockQty} ${item.unit}"})"
            )
            savedId
        }
        return Result.success(id)
    }

    suspend fun adjustStock(orgId: Long, item: ItemEntity, deltaQty: Double, reason: String): Result<Unit> {
        if (item.isService) return Result.failure(IllegalArgumentException("Services do not track stock."))
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Written reason is mandatory for stock adjustments."))
        if (deltaQty == 0.0) return Result.failure(IllegalArgumentException("Adjustment quantity cannot be zero."))

        db.withTransaction {
            val newBal = round2(item.stockQty + deltaQty)
            itemDao.adjustStock(item.id, deltaQty)
            itemDao.insertMovement(
                StockMovementEntity(
                    orgId = orgId,
                    itemId = item.id,
                    itemName = item.name,
                    deltaQty = deltaQty,
                    balanceAfter = newBal,
                    reason = reason.trim(),
                    referenceNo = "ADJ",
                    bsDate = BsCalendar.todayBsIso()
                )
            )
            log(
                orgId,
                BsCalendar.todayBsIso(),
                "STOCK_ADJUST",
                "Item #${item.id}",
                "${item.name}: delta $deltaQty ${item.unit}, reason: ${reason.trim()}"
            )
        }
        return Result.success(Unit)
    }

    fun isTrialExpiredReadOnly(org: OrganizationEntity): Boolean {
        if (org.licenseKey.isNotBlank()) return false
        val daysElapsed = ((System.currentTimeMillis() - org.trialStartedAt) / (1000L * 60L * 60L * 24L))
        return daysElapsed > 30
    }

    suspend fun saveBillDraft(
        org: OrganizationEntity,
        existingBillId: Long?,
        billType: String,
        party: PartyEntity?,
        buyerName: String,
        buyerPan: String,
        buyerAddress: String,
        bsDate: String,
        paymentMethod: String,
        lines: List<LineDraft>,
        notes: String,
        originalBillId: Long? = null,
        originalBillNumber: String = ""
    ): Result<Long> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one line item."))
        val normalizedLines = lines.map {
            if (!org.isVatRegistered) it.copy(vatPercent = 0.0) else it
        }
        val subtotal = round2(normalizedLines.sumOf { it.gross })
        val discountTotal = round2(normalizedLines.sumOf { it.discountAmount })
        val taxableAmount = round2(normalizedLines.sumOf { it.taxableAmount })
        val nonTaxableAmount = round2(normalizedLines.sumOf { it.nonTaxableAmount })
        val vatAmount = round2(normalizedLines.sumOf { it.vatAmount })
        val grandTotal = round2(normalizedLines.sumOf { it.lineTotal })
        val effectiveType = if (!org.isVatRegistered && billType !in listOf(BillType.CREDIT_NOTE, BillType.DEBIT_NOTE)) {
            BillType.PAN_INVOICE
        } else billType

        val billId = db.withTransaction {
            val bill = BillEntity(
                id = existingBillId ?: 0L,
                orgId = org.id,
                billNumber = "",
                fiscalYear = BsCalendar.fiscalYearForBs(bsDate),
                billType = effectiveType,
                status = BillStatus.DRAFT,
                originalBillId = originalBillId,
                originalBillNumber = originalBillNumber,
                partyId = party?.id,
                buyerNameSnapshot = buyerName.ifBlank { party?.name ?: "Cash customer" },
                buyerPanSnapshot = buyerPan.ifBlank { party?.pan ?: "" },
                buyerAddressSnapshot = buyerAddress.ifBlank { party?.address ?: "" },
                bsDate = bsDate,
                adDate = BsCalendar.bsIsoToAdIso(bsDate),
                paymentMethod = paymentMethod,
                subtotal = subtotal,
                discountTotal = discountTotal,
                taxableAmount = taxableAmount,
                nonTaxableAmount = nonTaxableAmount,
                vatAmount = vatAmount,
                grandTotal = grandTotal,
                paidAmount = 0.0,
                notes = notes.trim()
            )
            val id = billDao.insertBill(bill)
            billDao.deleteLinesForBill(id)
            billDao.insertLines(normalizedLines.map { l ->
                BillLineEntity(
                    billId = id,
                    itemId = l.itemId,
                    description = l.description,
                    hsCode = l.hsCode,
                    qty = l.qty,
                    unit = l.unit,
                    rate = l.rate,
                    discountPercent = l.discountPercent,
                    vatPercent = l.vatPercent,
                    taxableAmount = l.taxableAmount,
                    vatAmount = l.vatAmount,
                    lineTotal = l.lineTotal,
                    purchasePriceAtSale = l.purchasePrice
                )
            })
            log(org.id, bsDate, "DRAFT", "Invoice #$id", "total: ${Formatters.number(grandTotal)}")
            id
        }
        return Result.success(billId)
    }

    suspend fun discardDraft(orgId: Long, billId: Long) {
        db.withTransaction {
            billDao.deleteDraft(billId)
            log(orgId, BsCalendar.todayBsIso(), "DISCARD_DRAFT", "Draft #$billId", "Discarded unfinished draft")
        }
    }

    suspend fun issueBill(
        org: OrganizationEntity,
        existingDraftId: Long?,
        requestedType: String,
        party: PartyEntity?,
        buyerName: String,
        buyerPan: String,
        buyerAddress: String,
        bsDate: String,
        paymentMethod: String,
        lines: List<LineDraft>,
        notes: String,
        originalBillId: Long? = null,
        originalBillNumber: String = ""
    ): Result<BillWithLines> {
        if (isTrialExpiredReadOnly(org)) {
            return Result.failure(IllegalStateException("Trial ended (read-only mode). Activate a license in Settings -> License."))
        }
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one item."))
        val validLines = lines.filter { it.description.isNotBlank() && it.qty > 0.0 }
        if (validLines.isEmpty()) return Result.failure(IllegalArgumentException("Line items must have description and quantity > 0."))

        val effectiveType = when {
            requestedType == BillType.CREDIT_NOTE || requestedType == BillType.DEBIT_NOTE -> requestedType
            !org.isVatRegistered -> BillType.PAN_INVOICE
            else -> requestedType
        }

        val normalizedLines = validLines.map {
            if (!org.isVatRegistered) it.copy(vatPercent = 0.0) else it
        }
        val subtotal = round2(normalizedLines.sumOf { it.gross })
        val discountTotal = round2(normalizedLines.sumOf { it.discountAmount })
        val taxableAmount = round2(normalizedLines.sumOf { it.taxableAmount })
        val nonTaxableAmount = round2(normalizedLines.sumOf { it.nonTaxableAmount })
        val vatAmount = round2(normalizedLines.sumOf { it.vatAmount })
        val grandTotal = round2(normalizedLines.sumOf { it.lineTotal })

        // IRD Rule: Abbreviated tax invoice max Rs 10,000
        if (effectiveType == BillType.ABBREVIATED_TAX_INVOICE && grandTotal > 10_000.0) {
            return Result.failure(IllegalArgumentException("Abbreviated tax invoice cannot exceed Rs 10,000. Use a full Tax Invoice with buyer details."))
        }
        val resolvedBuyerName = buyerName.ifBlank { party?.name ?: if (effectiveType == BillType.ABBREVIATED_TAX_INVOICE) "Cash customer" else "" }
        if (effectiveType == BillType.TAX_INVOICE && resolvedBuyerName.isBlank()) {
            return Result.failure(IllegalArgumentException("Customer name is required for a Tax Invoice."))
        }
        val resolvedBuyerPan = buyerPan.ifBlank { party?.pan ?: "" }
        if (resolvedBuyerPan.isNotBlank() && !Formatters.isValidPan(resolvedBuyerPan)) {
            return Result.failure(IllegalArgumentException("Buyer PAN must be 9 digits."))
        }

        val issuedBillWithLines = db.withTransaction {
            val fy = BsCalendar.fiscalYearForBs(bsDate)
            val prefix = BsCalendar.fiscalYearPrefix(fy)
            val billNumber = when (effectiveType) {
                BillType.CREDIT_NOTE -> {
                    val seq = billDao.countIssuedNotes(org.id, fy, BillType.CREDIT_NOTE) + 1
                    "CN-$prefix-${seq.toString().padStart(6, '0')}"
                }
                BillType.DEBIT_NOTE -> {
                    val seq = billDao.countIssuedNotes(org.id, fy, BillType.DEBIT_NOTE) + 1
                    "DN-$prefix-${seq.toString().padStart(6, '0')}"
                }
                else -> {
                    val seq = billDao.countIssuedMainBills(org.id, fy) + 1
                    "$prefix-${seq.toString().padStart(6, '0')}"
                }
            }

            val isCredit = paymentMethod.equals("Credit", ignoreCase = true)
            val paidNow = if (isCredit || effectiveType == BillType.CREDIT_NOTE) 0.0 else grandTotal

            val bill = BillEntity(
                id = existingDraftId ?: 0L,
                orgId = org.id,
                billNumber = billNumber,
                fiscalYear = fy,
                billType = effectiveType,
                status = BillStatus.ISSUED,
                originalBillId = originalBillId,
                originalBillNumber = originalBillNumber,
                partyId = party?.id,
                buyerNameSnapshot = resolvedBuyerName.ifBlank { "Cash customer" },
                buyerPanSnapshot = resolvedBuyerPan,
                buyerAddressSnapshot = buyerAddress.ifBlank { party?.address ?: "" },
                bsDate = bsDate,
                adDate = BsCalendar.bsIsoToAdIso(bsDate),
                paymentMethod = paymentMethod,
                subtotal = subtotal,
                discountTotal = discountTotal,
                taxableAmount = taxableAmount,
                nonTaxableAmount = nonTaxableAmount,
                vatAmount = vatAmount,
                grandTotal = grandTotal,
                paidAmount = paidNow,
                notes = notes.trim(),
                issuedBy = "owner",
                issuedAt = System.currentTimeMillis(),
                cbmsSyncStatus = if (org.cbmsEnabled) "QUEUED" else "NOT_SENT",
                isRealtimeSync = org.cbmsEnabled
            )
            val billId = billDao.insertBill(bill)
            billDao.deleteLinesForBill(billId)

            val savedLines = normalizedLines.map { l ->
                BillLineEntity(
                    billId = billId,
                    itemId = l.itemId,
                    description = l.description,
                    hsCode = l.hsCode,
                    qty = l.qty,
                    unit = l.unit,
                    rate = l.rate,
                    discountPercent = l.discountPercent,
                    vatPercent = l.vatPercent,
                    taxableAmount = l.taxableAmount,
                    vatAmount = l.vatAmount,
                    lineTotal = l.lineTotal,
                    purchasePriceAtSale = l.purchasePrice
                )
            }
            billDao.insertLines(savedLines)

            // Adjust inventory stock
            var cogsTotal = 0.0
            var goodsRevTotal = 0.0
            var serviceRevTotal = 0.0

            for (l in normalizedLines) {
                val netLine = l.netAmount
                if (l.isService) {
                    serviceRevTotal = round2(serviceRevTotal + netLine)
                } else {
                    goodsRevTotal = round2(goodsRevTotal + netLine)
                }
                if (l.itemId != null && !l.isService) {
                    val item = itemDao.getById(l.itemId)
                    if (item != null && !item.isService) {
                        val delta = if (effectiveType == BillType.CREDIT_NOTE) l.qty else -l.qty
                        val newBal = round2(item.stockQty + delta)
                        itemDao.adjustStock(item.id, delta)
                        itemDao.insertMovement(
                            StockMovementEntity(
                                orgId = org.id,
                                itemId = item.id,
                                itemName = item.name,
                                deltaQty = delta,
                                balanceAfter = newBal,
                                reason = if (effectiveType == BillType.CREDIT_NOTE) "Sales return (Credit Note)" else "Sales bill",
                                referenceNo = billNumber,
                                bsDate = bsDate
                            )
                        )
                        val costPrice = if (l.purchasePrice > 0.0) l.purchasePrice else item.purchasePrice
                        if (costPrice > 0.0) {
                            cogsTotal = round2(cogsTotal + l.qty * costPrice)
                        }
                    }
                }
            }

            if (paidNow > 0.0) {
                paymentDao.insert(
                    PaymentEntity(
                        orgId = org.id,
                        billId = billId,
                        partyId = party?.id,
                        partyName = bill.buyerNameSnapshot,
                        direction = "IN_FROM_CUSTOMER",
                        amount = paidNow,
                        method = paymentMethod,
                        reference = billNumber,
                        bsDate = bsDate,
                        adDate = bill.adDate
                    )
                )
            }

            // Post balanced double-entry journal
            val jLines = mutableListOf<JournalLineEntity>()
            val assetCode = when {
                isCredit || effectiveType == BillType.CREDIT_NOTE -> "1030" to "Accounts Receivable"
                paymentMethod.equals("Cash", ignoreCase = true) -> "1010" to "Cash in Hand"
                else -> "1020" to "Bank Account"
            }

            if (effectiveType == BillType.CREDIT_NOTE) {
                if (goodsRevTotal > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4010", accountName = "Sales Revenue", accountType = "Revenue", debit = goodsRevTotal))
                if (serviceRevTotal > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4020", accountName = "Service Revenue", accountType = "Revenue", debit = serviceRevTotal))
                if (vatAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2020", accountName = "VAT Payable", accountType = "Liability", debit = vatAmount))
                jLines.add(JournalLineEntity(entryId = 0, accountCode = assetCode.first, accountName = assetCode.second, accountType = "Asset", credit = grandTotal))
                if (cogsTotal > 0.0) {
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "1040", accountName = "Inventory / Stock", accountType = "Asset", debit = cogsTotal))
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "5010", accountName = "Cost of Goods Sold", accountType = "Expense", credit = cogsTotal))
                }
            } else {
                jLines.add(JournalLineEntity(entryId = 0, accountCode = assetCode.first, accountName = assetCode.second, accountType = "Asset", debit = grandTotal))
                if (goodsRevTotal > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4010", accountName = "Sales Revenue", accountType = "Revenue", credit = goodsRevTotal))
                if (serviceRevTotal > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4020", accountName = "Service Revenue", accountType = "Revenue", credit = serviceRevTotal))
                if (vatAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2020", accountName = "VAT Payable", accountType = "Liability", credit = vatAmount))
                if (cogsTotal > 0.0 && effectiveType != BillType.DEBIT_NOTE) {
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "5010", accountName = "Cost of Goods Sold", accountType = "Expense", debit = cogsTotal))
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "1040", accountName = "Inventory / Stock", accountType = "Asset", credit = cogsTotal))
                }
            }
            postJournal(org.id, bsDate, fy, "BILL", billId, "${BillType.displayName(effectiveType)} $billNumber", jLines)
            log(org.id, bsDate, "ISSUE", "Invoice #$billId", "invoice_number: $billNumber, total: ${Formatters.number(grandTotal)}")

            billDao.getWithLines(billId)!!
        }

        // If CBMS enabled, attempt real-time submission
        if (org.cbmsEnabled) {
            syncSingleBillToCbms(org, issuedBillWithLines.bill)
        }

        return Result.success(billDao.getWithLines(issuedBillWithLines.bill.id) ?: issuedBillWithLines)
    }

    suspend fun syncSingleBillToCbms(org: OrganizationEntity, bill: BillEntity): CbmsResult {
        val result = CbmsClient.submitBill(org, bill)
        db.withTransaction {
            val updated = bill.copy(
                cbmsSynced = result.success,
                cbmsSyncStatus = if (result.success) "SYNCED" else "QUEUED",
                cbmsSyncMessage = result.message,
                isRealtimeSync = org.cbmsEnabled
            )
            billDao.updateBill(updated)
            log(
                org.id,
                BsCalendar.todayBsIso(),
                "CBMS_SYNC",
                bill.billNumber,
                if (result.success) "Synced to IRD CBMS: ${result.message}" else "CBMS pending: ${result.message}"
            )
        }
        return result
    }

    suspend fun syncPendingCbmsBills(org: OrganizationEntity): String {
        val pending = billDao.getPendingCbmsBills(org.id)
        if (pending.isEmpty()) return "All issued bills are already synced."
        var synced = 0
        var lastError = ""
        for (bill in pending) {
            val res = syncSingleBillToCbms(org, bill)
            if (res.success) synced++ else lastError = res.message
        }
        return if (synced == pending.size) {
            "Synced $synced bill(s) to IRD CBMS."
        } else {
            "Synced $synced/${pending.size}. Last error: $lastError"
        }
    }

    suspend fun recordBillPrint(org: OrganizationEntity, billId: Long): Result<String> {
        val bill = billDao.getById(billId) ?: return Result.failure(IllegalArgumentException("Bill not found."))
        if (bill.status != BillStatus.ISSUED) {
            return Result.failure(IllegalStateException("Only issued bills can be printed (drafts and cancelled bills cannot be printed)."))
        }
        val newCount = bill.printCount + 1
        val reprintLabel = if (newCount == 1) "" else "Copy of Original – ${newCount - 1}"
        db.withTransaction {
            billDao.updateBill(
                bill.copy(
                    printCount = newCount,
                    firstPrintedAt = bill.firstPrintedAt ?: System.currentTimeMillis(),
                    firstPrintedBy = bill.firstPrintedBy.ifBlank { "owner" }
                )
            )
            log(org.id, BsCalendar.todayBsIso(), "PRINT", "Invoice #${bill.id}", "bill: ${bill.billNumber}, print_count: $newCount")
        }
        return Result.success(reprintLabel)
    }

    suspend fun cancelBill(org: OrganizationEntity, billId: Long, reason: String): Result<Unit> {
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Cancellation reason is mandatory (IRD rule)."))
        val billWithLines = billDao.getWithLines(billId)
            ?: return Result.failure(IllegalArgumentException("Bill not found."))
        val bill = billWithLines.bill
        if (bill.status != BillStatus.ISSUED) {
            return Result.failure(IllegalStateException("Only issued bills can be cancelled."))
        }
        val activeNotes = billDao.countActiveNotesForBill(billId)
        if (activeNotes > 0) {
            return Result.failure(IllegalStateException("This bill has $activeNotes active Credit/Debit note(s). Cancel those notes first."))
        }

        val cancelledBill = db.withTransaction {
            val nowBs = BsCalendar.todayBsIso()
            val updated = bill.copy(
                status = BillStatus.CANCELLED,
                cancelledAt = System.currentTimeMillis(),
                cancelledBy = "owner",
                cancelReason = reason.trim(),
                cbmsSynced = false,
                cbmsSyncStatus = if (org.cbmsEnabled) "QUEUED" else "NOT_SENT"
            )
            billDao.updateBill(updated)
            paymentDao.cancelPaymentsForBill(billId, "Bill cancelled: ${reason.trim()}")

            // Reverse stock & compute COGS reversal
            var cogsTotal = 0.0
            var goodsRev = 0.0
            var serviceRev = 0.0
            for (line in billWithLines.lines) {
                val netLine = round2(line.taxableAmount + (line.lineTotal - line.taxableAmount - line.vatAmount))
                if (line.itemId != null) {
                    val item = itemDao.getById(line.itemId)
                    if (item != null && !item.isService) {
                        goodsRev = round2(goodsRev + netLine)
                        val delta = if (bill.billType == BillType.CREDIT_NOTE) -line.qty else line.qty
                        val newBal = round2(item.stockQty + delta)
                        itemDao.adjustStock(item.id, delta)
                        itemDao.insertMovement(
                            StockMovementEntity(
                                orgId = org.id,
                                itemId = item.id,
                                itemName = item.name,
                                deltaQty = delta,
                                balanceAfter = newBal,
                                reason = "Bill cancelled: ${reason.trim()}",
                                referenceNo = bill.billNumber,
                                bsDate = nowBs
                            )
                        )
                        val cp = if (line.purchasePriceAtSale > 0.0) line.purchasePriceAtSale else item.purchasePrice
                        if (cp > 0.0) cogsTotal = round2(cogsTotal + line.qty * cp)
                    } else {
                        serviceRev = round2(serviceRev + netLine)
                    }
                } else {
                    goodsRev = round2(goodsRev + netLine)
                }
            }

            // Reversal journal entry
            val jLines = mutableListOf<JournalLineEntity>()
            val isCredit = bill.paymentMethod.equals("Credit", ignoreCase = true)
            val assetCode = when {
                isCredit || bill.billType == BillType.CREDIT_NOTE -> "1030" to "Accounts Receivable"
                bill.paymentMethod.equals("Cash", ignoreCase = true) -> "1010" to "Cash in Hand"
                else -> "1020" to "Bank Account"
            }
            if (bill.billType == BillType.CREDIT_NOTE) {
                jLines.add(JournalLineEntity(entryId = 0, accountCode = assetCode.first, accountName = assetCode.second, accountType = "Asset", debit = bill.grandTotal))
                if (goodsRev > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4010", accountName = "Sales Revenue", accountType = "Revenue", credit = goodsRev))
                if (serviceRev > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4020", accountName = "Service Revenue", accountType = "Revenue", credit = serviceRev))
                if (bill.vatAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2020", accountName = "VAT Payable", accountType = "Liability", credit = bill.vatAmount))
                if (cogsTotal > 0.0) {
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "5010", accountName = "Cost of Goods Sold", accountType = "Expense", debit = cogsTotal))
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "1040", accountName = "Inventory / Stock", accountType = "Asset", credit = cogsTotal))
                }
            } else {
                if (goodsRev > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4010", accountName = "Sales Revenue", accountType = "Revenue", debit = goodsRev))
                if (serviceRev > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "4020", accountName = "Service Revenue", accountType = "Revenue", debit = serviceRev))
                if (bill.vatAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2020", accountName = "VAT Payable", accountType = "Liability", debit = bill.vatAmount))
                jLines.add(JournalLineEntity(entryId = 0, accountCode = assetCode.first, accountName = assetCode.second, accountType = "Asset", credit = bill.grandTotal))
                if (cogsTotal > 0.0 && bill.billType != BillType.DEBIT_NOTE) {
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "1040", accountName = "Inventory / Stock", accountType = "Asset", debit = cogsTotal))
                    jLines.add(JournalLineEntity(entryId = 0, accountCode = "5010", accountName = "Cost of Goods Sold", accountType = "Expense", credit = cogsTotal))
                }
            }
            postJournal(org.id, nowBs, bill.fiscalYear, "CANCEL_BILL", billId, "Cancelled ${bill.billNumber}: ${reason.trim()}", jLines)
            log(org.id, nowBs, "CANCEL", "Invoice #${bill.id}", "bill: ${bill.billNumber}, reason: ${reason.trim()}")
            updated
        }

        if (org.cbmsEnabled) {
            syncSingleBillToCbms(org, cancelledBill)
        }
        return Result.success(Unit)
    }

    suspend fun receiveCustomerPayment(
        org: OrganizationEntity,
        billId: Long,
        amount: Double,
        tdsDeducted: Double,
        method: String,
        reference: String,
        bsDate: String
    ): Result<Unit> {
        val bill = billDao.getById(billId) ?: return Result.failure(IllegalArgumentException("Bill not found."))
        val due = round2(bill.grandTotal - bill.paidAmount)
        if (amount <= 0.0 && tdsDeducted <= 0.0) return Result.failure(IllegalArgumentException("Enter payment amount."))
        val settled = round2(amount + tdsDeducted)
        if (settled > due + 0.01) return Result.failure(IllegalArgumentException("Payment exceeds due balance (${Formatters.rs(due)})."))

        db.withTransaction {
            val payId = paymentDao.insert(
                PaymentEntity(
                    orgId = org.id,
                    billId = billId,
                    partyId = bill.partyId,
                    partyName = bill.buyerNameSnapshot,
                    direction = "IN_FROM_CUSTOMER",
                    amount = round2(amount),
                    tdsDeducted = round2(tdsDeducted),
                    method = method,
                    reference = reference.trim(),
                    bsDate = bsDate,
                    adDate = BsCalendar.bsIsoToAdIso(bsDate)
                )
            )
            billDao.updateBill(bill.copy(paidAmount = round2(bill.paidAmount + settled)))
            val acct = if (method.equals("Cash", ignoreCase = true)) "1010" to "Cash in Hand" else "1020" to "Bank Account"
            val jLines = mutableListOf<JournalLineEntity>()
            if (amount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = acct.first, accountName = acct.second, accountType = "Asset", debit = round2(amount)))
            if (tdsDeducted > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "1070", accountName = "Advance Tax / TDS Receivable", accountType = "Asset", debit = round2(tdsDeducted)))
            jLines.add(JournalLineEntity(entryId = 0, accountCode = "1030", accountName = "Accounts Receivable", accountType = "Asset", credit = settled))
            postJournal(org.id, bsDate, bill.fiscalYear, "PAYMENT", payId, "Payment received for ${bill.billNumber}", jLines)
            log(org.id, bsDate, "PAYMENT", "Payment #$payId", "invoice: ${bill.billNumber}, amount: ${Formatters.number(settled)}")
        }
        return Result.success(Unit)
    }

    suspend fun recordPurchase(
        org: OrganizationEntity,
        supplier: PartyEntity?,
        supplierName: String,
        supplierPan: String,
        supplierBillNo: String,
        bsDate: String,
        paymentMethod: String,
        isImport: Boolean,
        customsDeclarationNo: String,
        customsDuty: Double,
        exciseDuty: Double,
        tdsType: String,
        tdsRate: Double,
        lines: List<LineDraft>,
        remarks: String
    ): Result<Long> {
        if (supplierName.isBlank() && supplier == null) return Result.failure(IllegalArgumentException("Select or enter a supplier."))
        if (supplierBillNo.isBlank()) return Result.failure(IllegalArgumentException("Supplier bill number is required."))
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one purchase item."))

        val resolvedName = supplier?.name ?: supplierName.trim()
        val resolvedPan = supplier?.pan?.ifBlank { supplierPan.trim() } ?: supplierPan.trim()
        if (resolvedPan.isNotBlank() && !Formatters.isValidPan(resolvedPan)) {
            return Result.failure(IllegalArgumentException("Supplier PAN must be 9 digits."))
        }

        val subtotal = round2(lines.sumOf { it.gross })
        val taxableAmount = round2(lines.sumOf { it.taxableAmount } + customsDuty + exciseDuty)
        val nonTaxableAmount = round2(lines.sumOf { it.nonTaxableAmount })
        val vatAmount = round2(lines.sumOf { it.vatAmount } + (customsDuty + exciseDuty) * if (org.isVatRegistered) 0.13 else 0.0)
        val grandTotal = round2(taxableAmount + nonTaxableAmount + vatAmount)
        val tdsAmount = if (tdsRate > 0.0) round2((taxableAmount + nonTaxableAmount) * tdsRate / 100.0) else 0.0
        val isCredit = paymentMethod.contains("credit", ignoreCase = true)
        val paidNow = if (isCredit) 0.0 else round2(grandTotal - tdsAmount)
        val fy = BsCalendar.fiscalYearForBs(bsDate)

        val purchaseId = db.withTransaction {
            val p = PurchaseEntity(
                orgId = org.id,
                supplierId = supplier?.id,
                supplierNameSnapshot = resolvedName,
                supplierPanSnapshot = resolvedPan,
                supplierBillNo = supplierBillNo.trim(),
                bsDate = bsDate,
                adDate = BsCalendar.bsIsoToAdIso(bsDate),
                fiscalYear = fy,
                paymentMethod = paymentMethod,
                isImport = isImport,
                customsDeclarationNo = customsDeclarationNo.trim(),
                customsDuty = round2(customsDuty),
                exciseDuty = round2(exciseDuty),
                subtotal = subtotal,
                taxableAmount = taxableAmount,
                nonTaxableAmount = nonTaxableAmount,
                vatAmount = vatAmount,
                tdsType = tdsType,
                tdsRate = tdsRate,
                tdsAmount = tdsAmount,
                grandTotal = grandTotal,
                paidAmount = paidNow,
                remarks = remarks.trim()
            )
            val id = purchaseDao.insertPurchase(p)
            purchaseDao.insertLines(lines.map { l ->
                PurchaseLineEntity(
                    purchaseId = id,
                    itemId = l.itemId,
                    description = l.description,
                    qty = l.qty,
                    unit = l.unit,
                    rate = l.rate,
                    discountPercent = l.discountPercent,
                    vatPercent = l.vatPercent,
                    taxableAmount = l.taxableAmount,
                    vatAmount = l.vatAmount,
                    lineTotal = l.lineTotal
                )
            })

            var inventoryValue = round2(customsDuty + exciseDuty)
            var directPurchaseValue = 0.0
            for (l in lines) {
                if (l.itemId != null && !l.isService) {
                    val item = itemDao.getById(l.itemId)
                    if (item != null && !item.isService) {
                        inventoryValue = round2(inventoryValue + l.netAmount)
                        val newBal = round2(item.stockQty + l.qty)
                        itemDao.adjustStock(item.id, l.qty)
                        itemDao.insertMovement(
                            StockMovementEntity(
                                orgId = org.id,
                                itemId = item.id,
                                itemName = item.name,
                                deltaQty = l.qty,
                                balanceAfter = newBal,
                                reason = "Purchase bill",
                                referenceNo = supplierBillNo.trim(),
                                bsDate = bsDate
                            )
                        )
                    } else {
                        directPurchaseValue = round2(directPurchaseValue + l.netAmount)
                    }
                } else {
                    directPurchaseValue = round2(directPurchaseValue + l.netAmount)
                }
            }

            if (paidNow > 0.0) {
                paymentDao.insert(
                    PaymentEntity(
                        orgId = org.id,
                        purchaseId = id,
                        partyId = supplier?.id,
                        partyName = resolvedName,
                        direction = "OUT_TO_SUPPLIER",
                        amount = paidNow,
                        tdsDeducted = tdsAmount,
                        method = paymentMethod,
                        reference = supplierBillNo.trim(),
                        bsDate = bsDate,
                        adDate = p.adDate
                    )
                )
            }

            val jLines = mutableListOf<JournalLineEntity>()
            if (inventoryValue > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "1040", accountName = "Inventory / Stock", accountType = "Asset", debit = inventoryValue))
            if (directPurchaseValue > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "5040", accountName = "Direct Purchases", accountType = "Expense", debit = directPurchaseValue))
            if (vatAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "1060", accountName = "VAT Receivable (Input VAT)", accountType = "Asset", debit = vatAmount))
            if (tdsAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2030", accountName = "TDS Payable", accountType = "Liability", credit = tdsAmount))
            val creditAcct = when {
                isCredit -> "2010" to "Accounts Payable" to "Liability"
                paymentMethod.equals("Cash", ignoreCase = true) -> "1010" to "Cash in Hand" to "Asset"
                else -> "1020" to "Bank Account" to "Asset"
            }
            jLines.add(
                JournalLineEntity(
                    entryId = 0,
                    accountCode = creditAcct.first.first,
                    accountName = creditAcct.first.second,
                    accountType = creditAcct.second,
                    credit = round2(grandTotal - tdsAmount)
                )
            )
            postJournal(org.id, bsDate, fy, "PURCHASE", id, "Purchase ${supplierBillNo.trim()} from $resolvedName", jLines)
            log(org.id, bsDate, "PURCHASE", "Purchase #$id", "bill: ${supplierBillNo.trim()}, supplier: $resolvedName, total: ${Formatters.number(grandTotal)}")
            id
        }
        return Result.success(purchaseId)
    }

    suspend fun paySupplier(
        org: OrganizationEntity,
        purchaseId: Long,
        amount: Double,
        method: String,
        reference: String,
        bsDate: String
    ): Result<Unit> {
        val pwl = purchaseDao.getWithLines(purchaseId) ?: return Result.failure(IllegalArgumentException("Purchase not found."))
        val p = pwl.purchase
        val due = round2(p.grandTotal - p.tdsAmount - p.paidAmount)
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be > 0."))
        if (amount > due + 0.01) return Result.failure(IllegalArgumentException("Payment exceeds due (${Formatters.rs(due)})."))

        db.withTransaction {
            val payId = paymentDao.insert(
                PaymentEntity(
                    orgId = org.id,
                    purchaseId = purchaseId,
                    partyId = p.supplierId,
                    partyName = p.supplierNameSnapshot,
                    direction = "OUT_TO_SUPPLIER",
                    amount = round2(amount),
                    method = method,
                    reference = reference.trim(),
                    bsDate = bsDate,
                    adDate = BsCalendar.bsIsoToAdIso(bsDate)
                )
            )
            purchaseDao.updatePurchase(p.copy(paidAmount = round2(p.paidAmount + amount)))
            val acct = if (method.equals("Cash", ignoreCase = true)) "1010" to "Cash in Hand" else "1020" to "Bank Account"
            postJournal(
                org.id, bsDate, p.fiscalYear, "PAYMENT", payId,
                "Paid supplier ${p.supplierNameSnapshot} for ${p.supplierBillNo}",
                listOf(
                    JournalLineEntity(entryId = 0, accountCode = "2010", accountName = "Accounts Payable", accountType = "Liability", debit = round2(amount)),
                    JournalLineEntity(entryId = 0, accountCode = acct.first, accountName = acct.second, accountType = "Asset", credit = round2(amount))
                )
            )
            log(org.id, bsDate, "PAYMENT", "Supplier Payment #$payId", "bill: ${p.supplierBillNo}, amount: ${Formatters.number(amount)}")
        }
        return Result.success(Unit)
    }

    suspend fun cancelPurchase(org: OrganizationEntity, purchaseId: Long, reason: String): Result<Unit> {
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Cancellation reason is mandatory."))
        val pwl = purchaseDao.getWithLines(purchaseId) ?: return Result.failure(IllegalArgumentException("Purchase not found."))
        val p = pwl.purchase
        if (p.status == "CANCELLED") return Result.failure(IllegalStateException("Already cancelled."))

        db.withTransaction {
            val nowBs = BsCalendar.todayBsIso()
            purchaseDao.updatePurchase(p.copy(status = "CANCELLED", cancelReason = reason.trim()))
            paymentDao.cancelPaymentsForPurchase(purchaseId, "Purchase cancelled: ${reason.trim()}")

            var inventoryValue = round2(p.customsDuty + p.exciseDuty)
            var directPurchaseValue = 0.0
            for (l in pwl.lines) {
                val netLine = round2(l.lineTotal - l.vatAmount)
                if (l.itemId != null) {
                    val item = itemDao.getById(l.itemId)
                    if (item != null && !item.isService) {
                        inventoryValue = round2(inventoryValue + netLine)
                        val newBal = round2(item.stockQty - l.qty)
                        itemDao.adjustStock(item.id, -l.qty)
                        itemDao.insertMovement(
                            StockMovementEntity(
                                orgId = org.id,
                                itemId = item.id,
                                itemName = item.name,
                                deltaQty = -l.qty,
                                balanceAfter = newBal,
                                reason = "Purchase cancelled: ${reason.trim()}",
                                referenceNo = p.supplierBillNo,
                                bsDate = nowBs
                            )
                        )
                    } else {
                        directPurchaseValue = round2(directPurchaseValue + netLine)
                    }
                } else {
                    directPurchaseValue = round2(directPurchaseValue + netLine)
                }
            }

            val jLines = mutableListOf<JournalLineEntity>()
            val isCredit = p.paymentMethod.contains("credit", ignoreCase = true)
            val creditAcct = when {
                isCredit -> "2010" to "Accounts Payable" to "Liability"
                p.paymentMethod.equals("Cash", ignoreCase = true) -> "1010" to "Cash in Hand" to "Asset"
                else -> "1020" to "Bank Account" to "Asset"
            }
            jLines.add(
                JournalLineEntity(
                    entryId = 0,
                    accountCode = creditAcct.first.first,
                    accountName = creditAcct.first.second,
                    accountType = creditAcct.second,
                    debit = round2(p.grandTotal - p.tdsAmount)
                )
            )
            if (p.tdsAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2030", accountName = "TDS Payable", accountType = "Liability", debit = p.tdsAmount))
            if (inventoryValue > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "1040", accountName = "Inventory / Stock", accountType = "Asset", credit = inventoryValue))
            if (directPurchaseValue > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "5040", accountName = "Direct Purchases", accountType = "Expense", credit = directPurchaseValue))
            if (p.vatAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "1060", accountName = "VAT Receivable (Input VAT)", accountType = "Asset", credit = p.vatAmount))
            postJournal(org.id, nowBs, p.fiscalYear, "CANCEL_PURCHASE", purchaseId, "Cancelled purchase ${p.supplierBillNo}: ${reason.trim()}", jLines)
            log(org.id, nowBs, "CANCEL", "Purchase #$purchaseId", "bill: ${p.supplierBillNo}, reason: ${reason.trim()}")
        }
        return Result.success(Unit)
    }

    suspend fun recordExpense(
        org: OrganizationEntity,
        category: String,
        paidTo: String,
        supplierPan: String,
        supplierBillNo: String,
        bsDate: String,
        paymentMethod: String,
        amount: Double,
        vatAmount: Double,
        isVatClaimable: Boolean,
        tdsType: String,
        tdsAmount: Double,
        notes: String
    ): Result<Long> {
        if (paidTo.isBlank() || amount <= 0.0) return Result.failure(IllegalArgumentException("Enter payee and valid amount."))
        val total = round2(amount + vatAmount)
        val fy = BsCalendar.fiscalYearForBs(bsDate)
        val expId = db.withTransaction {
            val id = expenseDao.insert(
                ExpenseEntity(
                    orgId = org.id,
                    category = category,
                    paidTo = paidTo.trim(),
                    supplierPan = supplierPan.trim(),
                    supplierBillNo = supplierBillNo.trim(),
                    bsDate = bsDate,
                    adDate = BsCalendar.bsIsoToAdIso(bsDate),
                    fiscalYear = fy,
                    paymentMethod = paymentMethod,
                    amount = round2(amount),
                    vatAmount = round2(vatAmount),
                    isVatClaimable = isVatClaimable,
                    tdsType = tdsType,
                    tdsAmount = round2(tdsAmount),
                    totalAmount = total,
                    notes = notes.trim()
                )
            )
            val expDebit = if (isVatClaimable) round2(amount) else total
            val jLines = mutableListOf<JournalLineEntity>()
            jLines.add(JournalLineEntity(entryId = 0, accountCode = "5030", accountName = "$category Expense", accountType = "Expense", debit = expDebit))
            if (isVatClaimable && vatAmount > 0.0) {
                jLines.add(JournalLineEntity(entryId = 0, accountCode = "1060", accountName = "VAT Receivable (Input VAT)", accountType = "Asset", debit = round2(vatAmount)))
            }
            if (tdsAmount > 0.0) {
                jLines.add(JournalLineEntity(entryId = 0, accountCode = "2030", accountName = "TDS Payable", accountType = "Liability", credit = round2(tdsAmount)))
            }
            val acct = if (paymentMethod.equals("Cash", ignoreCase = true)) "1010" to "Cash in Hand" else "1020" to "Bank Account"
            jLines.add(JournalLineEntity(entryId = 0, accountCode = acct.first, accountName = acct.second, accountType = "Asset", credit = round2(total - tdsAmount)))
            postJournal(org.id, bsDate, fy, "EXPENSE", id, "$category - ${paidTo.trim()}", jLines)
            log(org.id, bsDate, "EXPENSE", "Expense #$id", "$category to ${paidTo.trim()}, amount: ${Formatters.number(total)}")
            id
        }
        return Result.success(expId)
    }

    suspend fun cancelExpense(org: OrganizationEntity, expenseId: Long, reason: String): Result<Unit> {
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Reason is mandatory."))
        val exp = expenseDao.getById(expenseId) ?: return Result.failure(IllegalArgumentException("Expense not found."))
        if (exp.status == "CANCELLED") return Result.failure(IllegalStateException("Already cancelled."))

        db.withTransaction {
            val nowBs = BsCalendar.todayBsIso()
            expenseDao.update(exp.copy(status = "CANCELLED", cancelReason = reason.trim()))
            val expDebit = if (exp.isVatClaimable) exp.amount else exp.totalAmount
            val acct = if (exp.paymentMethod.equals("Cash", ignoreCase = true)) "1010" to "Cash in Hand" else "1020" to "Bank Account"
            val jLines = mutableListOf<JournalLineEntity>()
            jLines.add(JournalLineEntity(entryId = 0, accountCode = acct.first, accountName = acct.second, accountType = "Asset", debit = round2(exp.totalAmount - exp.tdsAmount)))
            if (exp.tdsAmount > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2030", accountName = "TDS Payable", accountType = "Liability", debit = exp.tdsAmount))
            jLines.add(JournalLineEntity(entryId = 0, accountCode = "5030", accountName = "${exp.category} Expense", accountType = "Expense", credit = expDebit))
            if (exp.isVatClaimable && exp.vatAmount > 0.0) {
                jLines.add(JournalLineEntity(entryId = 0, accountCode = "1060", accountName = "VAT Receivable (Input VAT)", accountType = "Asset", credit = exp.vatAmount))
            }
            postJournal(org.id, nowBs, exp.fiscalYear, "CANCEL_EXPENSE", expenseId, "Cancelled expense #$expenseId: ${reason.trim()}", jLines)
            log(org.id, nowBs, "CANCEL", "Expense #$expenseId", "reason: ${reason.trim()}")
        }
        return Result.success(Unit)
    }

    suspend fun saveEmployee(emp: EmployeeEntity): Result<Long> {
        if (emp.name.isBlank() || emp.monthlySalary <= 0.0) {
            return Result.failure(IllegalArgumentException("Enter employee name and monthly salary."))
        }
        val id = db.withTransaction {
            val savedId = payrollDao.insertEmployee(emp)
            log(emp.orgId, BsCalendar.todayBsIso(), "CREATE", "Employee #$savedId", "${emp.name}, Salary: ${Formatters.number(emp.monthlySalary)}")
            savedId
        }
        return Result.success(id)
    }

    suspend fun runMonthlyPayroll(
        org: OrganizationEntity,
        employees: List<EmployeeEntity>,
        bsYear: Int,
        bsMonth: Int
    ): Result<Int> {
        if (employees.isEmpty()) return Result.failure(IllegalArgumentException("Add employees first."))
        val bsDate = BsCalendar.BsDate(bsYear, bsMonth, BsCalendar.daysInMonth(bsYear, bsMonth)).iso()
        val monthKey = "%04d-%02d".format(bsYear, bsMonth)
        val monthLabel = "${BsCalendar.MONTH_NAMES_EN[bsMonth - 1]} $bsYear"
        val fy = BsCalendar.fiscalYearForBs(bsDate)

        db.withTransaction {
            for (emp in employees) {
                val calc = Formatters.calculateMonthlySalaryTax(emp.monthlySalary, emp.isMarried, emp.ssfEnabled)
                val runId = payrollDao.insertPayrollRun(
                    PayrollRunEntity(
                        orgId = org.id,
                        employeeId = emp.id,
                        employeeName = emp.name,
                        bsMonthKey = monthKey,
                        bsMonthLabel = monthLabel,
                        bsDate = bsDate,
                        grossSalary = calc.grossSalary,
                        ssfDeduction = calc.ssfDeduction,
                        taxableSalary = calc.taxableSalary,
                        salaryTds = calc.monthlyTds,
                        netPayable = calc.netPayable
                    )
                )
                val jLines = mutableListOf<JournalLineEntity>()
                jLines.add(JournalLineEntity(entryId = 0, accountCode = "5020", accountName = "Salary Expense", accountType = "Expense", debit = calc.grossSalary))
                if (calc.ssfDeduction > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2040", accountName = "SSF Payable", accountType = "Liability", credit = calc.ssfDeduction))
                if (calc.monthlyTds > 0.0) jLines.add(JournalLineEntity(entryId = 0, accountCode = "2030", accountName = "TDS Payable", accountType = "Liability", credit = calc.monthlyTds))
                jLines.add(JournalLineEntity(entryId = 0, accountCode = "1020", accountName = "Bank Account", accountType = "Asset", credit = calc.netPayable))
                postJournal(org.id, bsDate, fy, "PAYROLL", runId, "Salary for ${emp.name} ($monthLabel)", jLines)
            }
            log(org.id, bsDate, "PAYROLL", "Payroll $monthLabel", "Processed ${employees.size} employee(s)")
        }
        return Result.success(employees.size)
    }

    suspend fun recordTaxDeposit(
        org: OrganizationEntity,
        taxType: String,
        bsPeriod: String,
        amount: Double,
        bsDate: String,
        voucherRef: String,
        notes: String
    ): Result<Long> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Deposit amount must be > 0."))
        val fy = BsCalendar.fiscalYearForBs(bsDate)
        val id = db.withTransaction {
            val depId = taxDepositDao.insert(
                TaxDepositEntity(
                    orgId = org.id,
                    taxType = taxType,
                    bsPeriod = bsPeriod,
                    amount = round2(amount),
                    bsDate = bsDate,
                    voucherRef = voucherRef.trim(),
                    notes = notes.trim()
                )
            )
            val debitAcct = when (taxType) {
                "VAT" -> Triple("2020", "VAT Payable", "Liability")
                "TDS" -> Triple("2030", "TDS Payable", "Liability")
                else -> Triple("1070", "Advance Tax / TDS Receivable", "Asset")
            }
            postJournal(
                org.id, bsDate, fy, "TAX_DEPOSIT", depId,
                "$taxType deposit ($bsPeriod) Ref: ${voucherRef.trim()}",
                listOf(
                    JournalLineEntity(entryId = 0, accountCode = debitAcct.first, accountName = debitAcct.second, accountType = debitAcct.third, debit = round2(amount)),
                    JournalLineEntity(entryId = 0, accountCode = "1020", accountName = "Bank Account", accountType = "Asset", credit = round2(amount))
                )
            )
            log(org.id, bsDate, "TAX_DEPOSIT", "$taxType Deposit #$depId", "period: $bsPeriod, amount: ${Formatters.number(amount)}")
            depId
        }
        return Result.success(id)
    }

    private suspend fun postJournal(
        orgId: Long,
        bsDate: String,
        fiscalYear: String,
        sourceType: String,
        sourceId: Long,
        narration: String,
        lines: List<JournalLineEntity>
    ) {
        if (lines.isEmpty()) return
        val entryId = journalDao.insertEntry(
            JournalEntryEntity(
                orgId = orgId,
                bsDate = bsDate,
                adDate = BsCalendar.bsIsoToAdIso(bsDate),
                fiscalYear = fiscalYear,
                sourceType = sourceType,
                sourceId = sourceId,
                narration = narration
            )
        )
        journalDao.insertLines(lines.map { it.copy(entryId = entryId) })
    }

    private suspend fun log(
        orgId: Long,
        bsDate: String,
        action: String,
        recordLabel: String,
        details: String
    ) {
        logDao.insert(
            ActivityLogEntity(
                orgId = orgId,
                bsDate = bsDate,
                user = "owner",
                action = action,
                recordLabel = recordLabel,
                details = details
            )
        )
    }
}
