package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

data class CbmsResult(
    val success: Boolean,
    val statusCode: Int,
    val message: String
)

object CbmsClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

    suspend fun submitBill(org: OrganizationEntity, bill: BillEntity): CbmsResult = withContext(Dispatchers.IO) {
        if (!org.cbmsEnabled) {
            return@withContext CbmsResult(false, 0, "CBMS is not enabled in Settings.")
        }
        if (org.cbmsUsername.isBlank() || org.cbmsPassword.isBlank()) {
            return@withContext CbmsResult(false, 0, "Missing CBMS username or password.")
        }

        val isReturn = bill.status == BillStatus.CANCELLED || bill.billType == BillType.CREDIT_NOTE
        val baseUrl = org.cbmsServerUrl.trimEnd('/')
        val endpoint = if (isReturn) "$baseUrl/api/billreturn" else "$baseUrl/api/bill"

        val payload = JSONObject().apply {
            put("username", org.cbmsUsername.trim())
            put("password", org.cbmsPassword)
            put("seller_pan", org.panVatNumber.trim())
            put("buyer_pan", bill.buyerPanSnapshot.trim())
            put("buyer_name", bill.buyerNameSnapshot)
            put("fiscal_year", bill.fiscalYear)
            if (isReturn) {
                put("ref_invoice_number", bill.originalBillNumber.ifBlank { bill.billNumber })
                put("credit_note_number", bill.billNumber)
                put("credit_note_date", bill.bsDate)
                put("reason_for_return", bill.cancelReason.ifBlank { bill.notes.ifBlank { "Sales return / cancellation" } })
            } else {
                put("invoice_number", bill.billNumber)
                put("invoice_date", bill.bsDate)
            }
            put("total_sales", bill.grandTotal)
            put("taxable_sales_vat", bill.taxableAmount)
            put("vat", bill.vatAmount)
            put("excisable_amount", 0.0)
            put("excise", 0.0)
            put("taxable_sales_hst", 0.0)
            put("hst", 0.0)
            put("amount_for_esf", 0.0)
            put("esf", 0.0)
            put("export_sales", 0.0)
            put("tax_exempted_sales", bill.nonTaxableAmount)
            put("isrealtime", true)
            put("datetimeclient", Instant.now().toString())
        }

        try {
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(JSON_TYPE))
                .build()
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    CbmsResult(true, response.code, bodyStr.ifBlank { "Accepted by IRD CBMS (HTTP ${response.code})" })
                } else {
                    CbmsResult(false, response.code, "HTTP ${response.code}: ${bodyStr.take(180).ifBlank { response.message }}")
                }
            }
        } catch (e: Exception) {
            CbmsResult(false, -1, "Network error (queued offline): ${e.message ?: "Unable to reach CBMS"}")
        }
    }
}
