package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.contracts.MyTokenContract
import com.template.states.MyTokenState
import net.corda.core.contracts.StateAndRef
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder

@InitiatingFlow
@StartableByRPC
class TransferTokenFlow(
    private val tokenRef: StateAndRef<MyTokenState>,
    private val newOwner: Party
) : FlowLogic<SignedTransaction>() {

    @Suspendable
    override fun call(): SignedTransaction {
        val input = tokenRef.state.data
        val output = input.copy(owner = newOwner)
        val notary = tokenRef.state.notary

        val txBuilder = TransactionBuilder(notary)
            .addInputState(tokenRef)
            .addOutputState(output, MyTokenContract.ID)
            .addCommand(MyTokenContract.Commands.Transfer(), listOf(ourIdentity.owningKey, newOwner.owningKey))

        txBuilder.verify(serviceHub)
        val ptx = serviceHub.signInitialTransaction(txBuilder)
        val session = initiateFlow(newOwner)
        val stx = subFlow(CollectSignaturesFlow(ptx, listOf(session)))
        return subFlow(FinalityFlow(stx, listOf(session)))
    }
}

@InitiatedBy(TransferTokenFlow::class)
class TransferTokenResponderFlow(private val session: FlowSession) : FlowLogic<SignedTransaction>() {
    @Suspendable
    override fun call(): SignedTransaction {
        val signFlow = object : SignTransactionFlow(session) {
            override fun checkTransaction(stx: SignedTransaction) = Unit
        }
        val txId = subFlow(signFlow).id
        return subFlow(ReceiveFinalityFlow(session, expectedTxId = txId))
    }
}
