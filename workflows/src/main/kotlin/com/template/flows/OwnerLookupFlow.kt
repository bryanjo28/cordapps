package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.states.RupiahState
import net.corda.core.contracts.StateRef
import net.corda.core.crypto.SecureHash
import net.corda.core.flows.*
import net.corda.core.serialization.CordaSerializable
import net.corda.core.transactions.SignedTransaction

@CordaSerializable
data class OwnerLookupResult(
    val owner: String,
    val issuer: String,
    val amount: Int
)

@InitiatingFlow
@StartableByRPC
class OwnerLookupFlow(
    private val txHash: String,
    private val index: Int
) : FlowLogic<OwnerLookupResult>() {

    @Suspendable
    override fun call(): OwnerLookupResult {

        val stateRef = StateRef(SecureHash.parse(txHash), index)

        val stateAndRef = try {
            serviceHub.toStateAndRef<RupiahState>(stateRef)
        } catch (e: Exception) {
            throw FlowException("StateRef $txHash($index) tidak ditemukan pada node ${ourIdentity.name.organisation}.")
        }

        val data = stateAndRef.state.data

        return OwnerLookupResult(
            owner = data.owner.name.organisation,
            issuer = data.issuer.name.organisation,
            amount = data.amount
        )
    }
}

@InitiatedBy(OwnerLookupFlow::class)
class OwnerLookupResponderFlow(
    private val session: FlowSession
) : FlowLogic<Unit>() {

    @Suspendable
    override fun call() {
        // Tidak ada aksi
    }
}
