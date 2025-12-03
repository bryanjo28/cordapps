package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.contracts.RupiahContract
import com.template.states.RupiahState
import net.corda.core.contracts.StateRef
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder
import net.corda.core.utilities.ProgressTracker
import net.corda.core.serialization.CordaSerializable

// =============================
// 1. Response untuk RPC / REST
// =============================
@CordaSerializable
data class IssueResult(
    val txId: String,
    val index: Int
)

// =======================================
// 2. Initiating Flow (DIPANGGIL DARI RPC)
// =======================================
@InitiatingFlow
@StartableByRPC
class IssueRupiahFlow(
    private val amount: Int,
    private val owner: Party
) : FlowLogic<IssueResult>() {

    @Suspendable
    override fun call(): IssueResult {

        // ------------- Prepare -------------
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        val output = RupiahState(
            amount = amount,
            issuer = issuer,
            owner = owner
        )

        // ------------- Build tx -------------

        val txBuilder = TransactionBuilder(notary)
            .addOutputState(output, RupiahContract.ID)
            .addCommand(
                RupiahContract.Commands.Issue(),
                listOf(issuer.owningKey, owner.owningKey)
            )

        txBuilder.verify(serviceHub)

        // ------------- Collect signatures -------------

        val ptx = serviceHub.signInitialTransaction(txBuilder)

        val ownerSession = initiateFlow(owner)
        val stx = subFlow(CollectSignaturesFlow(ptx, listOf(ownerSession)))

        val finalTx = subFlow(FinalityFlow(stx, listOf(ownerSession)))

        // ------------- Find the correct output index -------------
        val index = finalTx.tx.outputs.indexOfFirst { it.data is RupiahState }

        return IssueResult(
            txId = finalTx.id.toString(),
            index = index
        )
    }
}
