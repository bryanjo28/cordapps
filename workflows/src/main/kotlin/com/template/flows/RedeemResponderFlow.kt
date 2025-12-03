package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import net.corda.core.flows.*
import net.corda.core.transactions.SignedTransaction

/**
 * Responder untuk RedeemRupiahFlow
 * Dijalankan otomatis oleh ISSUER (Bank Indonesia)
 * ketika Owner melakukan redeem.
 */
@InitiatedBy(RedeemRupiahFlow::class)
class RedeemRupiahResponderFlow(
    private val counterpartySession: FlowSession
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {

        // Step 1: Sign transaction
        val signFlow = object : SignTransactionFlow(counterpartySession) {
            override fun checkTransaction(stx: SignedTransaction) {
                // Bisa tambahkan pengecekan di sini jika perlu
                logger.info("📩 Issuer received redeem transaction for signing: ${stx.id}")
            }
        }

        val txId = subFlow(signFlow).id

        // Step 2: Finality (record di vault)
        return subFlow(ReceiveFinalityFlow(counterpartySession, expectedTxId = txId))
    }
}
