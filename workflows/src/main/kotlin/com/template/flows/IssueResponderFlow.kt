package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import net.corda.core.flows.*
import net.corda.core.transactions.SignedTransaction

/**
 * Responder flow untuk IssueRupiahFlow.
 * Node owner akan:
 *  1. Menerima transaksi
 *  2. Memeriksa transaksi (optional)
 *  3. Menandatangani transaksi
 *  4. Menerima finality dari initiator
 */
@InitiatedBy(IssueRupiahFlow::class)
class IssueRupiahResponderFlow(
    private val session: FlowSession
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {

        // 1) Cek & tanda tangan transaksi
        val signTxFlow = object : SignTransactionFlow(session) {
            override fun checkTransaction(stx: SignedTransaction) {
                // Bisa ditambah pengecekan custom jika perlu
                // ex: val out = stx.tx.outputsOfType<RupiahState>().single()
                // if (out.amount <= 0) throw FlowException("Invalid amount")
            }
        }

        val txId = subFlow(signTxFlow).id

        // 2) Finality (menerima final transaction dari initiator)
        return subFlow(ReceiveFinalityFlow(session, expectedTxId = txId))
    }
}
