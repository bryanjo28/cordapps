package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.contracts.RupiahContract
import com.template.states.RupiahState
import net.corda.core.contracts.StateRef
import net.corda.core.crypto.SecureHash
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder
import net.corda.core.serialization.CordaSerializable

// ===============================
// RESPONSE STRUCT (optional)
// ===============================
@CordaSerializable
data class TransferResult(
    val txId: String,
    val index: Int
)

// ============================================
// 1. INITIATING FLOW
// ============================================
@InitiatingFlow
@StartableByRPC
class TransferRupiahFlow(
    private val txHash: String,
    private val index: Int,
    private val newOwner: Party
) : FlowLogic<TransferResult>() {

    @Suspendable
    override fun call(): TransferResult {

        // ---------------------------
        // 1) Ambil input StateRef
        // ---------------------------

        val stateRef = StateRef(
            SecureHash.parse(txHash),
            index
        )

        val inputStateAndRef = serviceHub.toStateAndRef<RupiahState>(stateRef)
        val input = inputStateAndRef.state.data
        val notary = inputStateAndRef.state.notary

        // ---------------------------
        // 2) Validasi siapa pemilik
        // ---------------------------

        check(input.owner == ourIdentity) {
            "Only the current owner (${input.owner}) can transfer this token. You are ${ourIdentity}."
        }

        // ---------------------------
        // 3) Buat output baru
        // ---------------------------

        val output = input.copy(owner = newOwner)

        // ---------------------------
        // 4) Build transaction
        // ---------------------------

        val txBuilder = TransactionBuilder(notary)
            .addInputState(inputStateAndRef)
            .addOutputState(output, RupiahContract.ID)
            .addCommand(
                RupiahContract.Commands.Transfer(),
                listOf(input.owner.owningKey, newOwner.owningKey)
            )

        txBuilder.verify(serviceHub)

        // ---------------------------
        // 5) Sign oleh current owner
        // ---------------------------

        val ptx = serviceHub.signInitialTransaction(txBuilder)

        // ---------------------------
        // 6) Collect signature dari newOwner
        // ---------------------------

        val newOwnerSession = initiateFlow(newOwner)
        val stx =
            subFlow(CollectSignaturesFlow(ptx, listOf(newOwnerSession)))

        // ---------------------------
        // 7) Finality
        // ---------------------------

        val finalTx =
            subFlow(FinalityFlow(stx, listOf(newOwnerSession)))

        // ---------------------------
        // 8) Cari output index RupiahState baru
        // ---------------------------

        val newIndex = finalTx.tx.outputs.indexOfFirst {
            it.data is RupiahState
        }

        return TransferResult(
            txId = finalTx.id.toString(),
            index = newIndex
        )
    }
}
