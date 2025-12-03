package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.contracts.RupiahContract
import com.template.states.RupiahState
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.node.services.Vault
import net.corda.core.node.services.vault.QueryCriteria
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder

@InitiatingFlow
@StartableByRPC
class MergeRupiahFlow(private val issuer: Party) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {
        val criteria = QueryCriteria.VaultQueryCriteria(Vault.StateStatus.UNCONSUMED)
        val allStates = serviceHub.vaultService.queryBy(RupiahState::class.java, criteria).states

        // 🔹 gunakan .name comparison agar selalu cocok
        val myStates = allStates.filter {
            it.state.data.owner.name == ourIdentity.name &&
                    it.state.data.issuer.name == issuer.name
        }

        require(myStates.isNotEmpty()) { "No states found for owner=${ourIdentity.name} and issuer=${issuer.name}" }
        if (myStates.size == 1) {
            throw FlowException("Only one state found. Merge requires at least 2 states.")
        }

        val notary = myStates.first().state.notary
        val totalAmount = myStates.sumOf { it.state.data.amount }

        val mergedState = RupiahState(
            amount = totalAmount,
            issuer = issuer,
            owner = ourIdentity
        )

        val txBuilder = TransactionBuilder(notary)
            .addOutputState(mergedState, RupiahContract.ID)
            .addCommand(
                RupiahContract.Commands.Transfer(),
                listOf(ourIdentity.owningKey)
            )

        myStates.forEach { txBuilder.addInputState(it) }

        txBuilder.verify(serviceHub)
        val ptx = serviceHub.signInitialTransaction(txBuilder)
        return subFlow(FinalityFlow(ptx, emptyList()))
    }
}

@InitiatedBy(MergeRupiahFlow::class)
class MergeRupiahResponderFlow(private val session: FlowSession) : FlowLogic<SignedTransaction>() {
    @Suspendable
    override fun call(): SignedTransaction {
        return subFlow(ReceiveFinalityFlow(session))
    }
}
