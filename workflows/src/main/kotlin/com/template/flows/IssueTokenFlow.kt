package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.contracts.MyTokenContract
import com.template.states.MyTokenState
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder

@InitiatingFlow
                @StartableByRPC
                class IssueTokenFlow(
                    private val amount: Int,
                    private val owner: Party
                ) : FlowLogic<SignedTransaction>() {

                    @Suspendable
                    override fun call(): SignedTransaction {
                        val notary = serviceHub.networkMapCache.notaryIdentities.first()
                        val output = MyTokenState(amount, owner)

                        val txBuilder = TransactionBuilder(notary)
                            .addOutputState(output, MyTokenContract.ID)
                            .addCommand(MyTokenContract.Commands.Issue(), listOf(ourIdentity.owningKey, owner.owningKey))

        txBuilder.verify(serviceHub)
        val ptx = serviceHub.signInitialTransaction(txBuilder)
        val session = initiateFlow(owner)
        val stx = subFlow(CollectSignaturesFlow(ptx, listOf(session)))
        return subFlow(FinalityFlow(stx, listOf(session)))
    }
}

@InitiatedBy(IssueTokenFlow::class)
class IssueTokenResponderFlow(private val session: FlowSession) : FlowLogic<SignedTransaction>() {
    @Suspendable
    override fun call(): SignedTransaction {
        val signFlow = object : SignTransactionFlow(session) {
            override fun checkTransaction(stx: SignedTransaction) = Unit
        }
        val txId = subFlow(signFlow).id
        return subFlow(ReceiveFinalityFlow(session, expectedTxId = txId))
    }
}
