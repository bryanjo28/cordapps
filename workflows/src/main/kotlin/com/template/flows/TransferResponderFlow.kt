package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import net.corda.core.flows.*
import net.corda.core.transactions.SignedTransaction

@InitiatedBy(TransferRupiahFlow::class)
class TransferRupiahResponderFlow(
    private val session: FlowSession
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {

        // Node newOwner cek & sign transaksi
        val signFlow = object : SignTransactionFlow(session) {
            override fun checkTransaction(stx: SignedTransaction) {
                // Add validations here if needed
            }
        }

        val txId = subFlow(signFlow).id

        return subFlow(
            ReceiveFinalityFlow(
                session,
                expectedTxId = txId
            )
        )
    }
}
