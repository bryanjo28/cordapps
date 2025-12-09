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
    val newOwnerIndex: Int,
    val remainingOwnerIndex: Int? // null kalau full transfer
)

// ============================================
// 1. INITIATING FLOW
// ============================================
//@InitiatingFlow
//@StartableByRPC
//class TransferRupiahFlow(
//    private val txHash: String,
//    private val index: Int,
//    private val newOwner: Party
//) : FlowLogic<TransferResult>() {
//
//    @Suspendable
//    override fun call(): TransferResult {
//
//        // ---------------------------
//        // 1) Ambil input StateRef
//        // ---------------------------
//
//        val stateRef = StateRef(
//            SecureHash.parse(txHash),
//            index
//        )
//
//        val inputStateAndRef = serviceHub.toStateAndRef<RupiahState>(stateRef)
//        val input = inputStateAndRef.state.data
//        val notary = inputStateAndRef.state.notary
//
//        // ---------------------------
//        // 2) Validasi siapa pemilik
//        // ---------------------------
//
//        check(input.owner == ourIdentity) {
//            "Only the current owner (${input.owner}) can transfer this token. You are ${ourIdentity}."
//        }
//
//        // ---------------------------
//        // 3) Buat output baru
//        // ---------------------------
//
//        val output = input.copy(owner = newOwner)
//
//        // ---------------------------
//        // 4) Build transaction
//        // ---------------------------
//
//        val txBuilder = TransactionBuilder(notary)
//            .addInputState(inputStateAndRef)
//            .addOutputState(output, RupiahContract.ID)
//            .addCommand(
//                RupiahContract.Commands.Transfer(),
//                listOf(input.owner.owningKey, newOwner.owningKey)
//            )
//
//        txBuilder.verify(serviceHub)
//
//        // ---------------------------
//        // 5) Sign oleh current owner
//        // ---------------------------
//
//        val ptx = serviceHub.signInitialTransaction(txBuilder)
//
//        // ---------------------------
//        // 6) Collect signature dari newOwner
//        // ---------------------------
//
//        val newOwnerSession = initiateFlow(newOwner)
//        val stx =
//            subFlow(CollectSignaturesFlow(ptx, listOf(newOwnerSession)))
//
//        // ---------------------------
//        // 7) Finality
//        // ---------------------------
//
//        val finalTx =
//            subFlow(FinalityFlow(stx, listOf(newOwnerSession)))
//
//        // ---------------------------
//        // 8) Cari output index RupiahState baru
//        // ---------------------------
//
//        val newIndex = finalTx.tx.outputs.indexOfFirst {
//            it.data is RupiahState
//        }
//
//        return TransferResult(
//            txId = finalTx.id.toString(),
//            index = newIndex
//        )
//    }
//}

@InitiatingFlow
@StartableByRPC
class TransferRupiahFlow(
    private val txHash: String,
    private val index: Int,
    private val newOwner: Party,
    private val amountToTransfer: Int      // ⬅️ baru
) : FlowLogic<TransferResult>() {

    @Suspendable
    override fun call(): TransferResult {

        // 1) Ambil input state
        val stateRef = StateRef(
            SecureHash.parse(txHash),
            index
        )

        val inputStateAndRef = serviceHub.toStateAndRef<RupiahState>(stateRef)
        val input = inputStateAndRef.state.data
        val notary = inputStateAndRef.state.notary

        // 2) Validasi pemilik & jumlah
        check(input.owner == ourIdentity) {
            "Only the current owner (${input.owner}) can transfer this token. You are $ourIdentity."
        }

        require(amountToTransfer > 0) {
            "Transfer amount must be positive."
        }

        require(amountToTransfer <= input.amount) {
            "Transfer amount ($amountToTransfer) cannot exceed current balance (${input.amount})."
        }

        // 3) Siapkan outputs
        val outputs = mutableListOf<RupiahState>()

        // a) bagian yang pindah ke newOwner
        val toNewOwner = input.copy(
            owner = newOwner,
            amount = amountToTransfer
        )
        outputs += toNewOwner

        // b) kembalian ke owner lama (kalau ada sisa)
        val remainingAmount = input.amount - amountToTransfer
        if (remainingAmount > 0) {
            val changeToOldOwner = input.copy(
                amount = remainingAmount
                // owner tetap input.owner
            )
            outputs += changeToOldOwner
        }

        // 4) Build tx
        val txBuilder = TransactionBuilder(notary)
            .addInputState(inputStateAndRef)
            .addCommand(
                RupiahContract.Commands.Transfer(),
                listOf(input.owner.owningKey, newOwner.owningKey)
            )

        outputs.forEach {
            txBuilder.addOutputState(it, RupiahContract.ID)
        }

        txBuilder.verify(serviceHub)

        // 5) Sign oleh owner lama
        val ptx = serviceHub.signInitialTransaction(txBuilder)

        // 6) Collect signature dari newOwner
        val newOwnerSession = initiateFlow(newOwner)
        val stx = subFlow(CollectSignaturesFlow(ptx, listOf(newOwnerSession)))

        // 7) Finality
        val finalTx = subFlow(FinalityFlow(stx, listOf(newOwnerSession)))

        // 8) Cari index untuk masing-masing owner
        var newOwnerIndex: Int? = null
        var remainingOwnerIndex: Int? = null

        finalTx.tx.outputs.forEachIndexed { idx, state ->
            val data = state.data
            if (data is RupiahState) {
                if (data.owner == newOwner && data.amount == amountToTransfer) {
                    newOwnerIndex = idx
                }
                if (data.owner == input.owner && data.amount == remainingAmount && remainingAmount > 0) {
                    remainingOwnerIndex = idx
                }
            }
        }

        return TransferResult(
            txId = finalTx.id.toString(),
            newOwnerIndex = newOwnerIndex
                ?: throw FlowException("New owner output not found"),
            remainingOwnerIndex = remainingOwnerIndex // boleh null kalau full transfer
        )
    }
}

