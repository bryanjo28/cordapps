package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.contracts.RupiahContract
import com.template.states.RupiahState
import net.corda.core.contracts.StateAndRef
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.node.services.Vault
import net.corda.core.node.services.vault.QueryCriteria
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder

@InitiatingFlow
@StartableByRPC
class RedeemRupiahFlow(
    private val amountToRedeem: Int,
    private val issuer: Party
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {

        require(amountToRedeem > 0) { "Redeem amount must be positive." }
        check(ourIdentity != issuer) { "Issuer cannot redeem its own tokens." }

        // Query vault for our owned RupiahState
        val criteria = QueryCriteria.VaultQueryCriteria(Vault.StateStatus.UNCONSUMED)
        val allStates = serviceHub.vaultService.queryBy(RupiahState::class.java, criteria).states

        val myStates = allStates.filter {
            it.state.data.owner == ourIdentity &&
                    it.state.data.issuer == issuer
        }

        if (myStates.isEmpty()) {
            throw IllegalArgumentException("❌ You do not own any RupiahState issued by $issuer")
        }

        // Cari state yang amount ≥ request
        val stateToUse = myStates.firstOrNull {
            it.state.data.amount >= amountToRedeem
        } ?: throw IllegalArgumentException(
            "❌ Not enough balance to redeem $amountToRedeem."
        )

        val inputState = stateToUse.state.data
        val notary = stateToUse.state.notary
        val remaining = inputState.amount - amountToRedeem

        // Logging
        logger.info("🔍 Redeem started:")
        logger.info("   Input amount = ${inputState.amount}")
        logger.info("   Redeem amount = $amountToRedeem")
        logger.info("   Remaining = $remaining")

        val txBuilder = TransactionBuilder(notary)
            .addInputState(stateToUse)
            .addCommand(
                RupiahContract.Commands.Redeem(),
                listOf(inputState.owner.owningKey, issuer.owningKey)
            )

        // Kalau ada sisa → keluarkan output
        if (remaining > 0) {
            val output = inputState.copy(amount = remaining)
            txBuilder.addOutputState(output, RupiahContract.ID)
        }

        txBuilder.verify(serviceHub)

        // Sign oleh pemilik
        val ptx = serviceHub.signInitialTransaction(txBuilder)

        // Sign oleh issuer
        val issuerSession = initiateFlow(issuer)
        val stx = subFlow(CollectSignaturesFlow(ptx, listOf(issuerSession)))

        // Finality
        return subFlow(FinalityFlow(stx, listOf(issuerSession)))
    }
}
