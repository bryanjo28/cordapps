package com.template.contracts

import com.template.states.MyTokenState
import net.corda.core.contracts.*
import net.corda.core.transactions.LedgerTransaction

class MyTokenContract : Contract {
    companion object {
        const val ID = "com.template.contracts.MyTokenContract"
    }

    override fun verify(tx: LedgerTransaction) {
        val command = tx.commandsOfType<Commands>().single()
        when (command.value) {
            is Commands.Issue -> verifyIssue(tx)
            is Commands.Transfer -> verifyTransfer(tx)
            else -> throw IllegalArgumentException("Unknown command.")
        }
    }

    private fun verifyIssue(tx: LedgerTransaction) {
        require(tx.inputStates.isEmpty()) { "Issue transaction must not have inputs." }
        require(tx.outputStates.size == 1) { "Issue transaction must have exactly one output." }

        val output = tx.outputsOfType<MyTokenState>().single()
        require(output.amount > 0) { "Token amount must be positive." }
    }

    private fun verifyTransfer(tx: LedgerTransaction) {
        require(tx.inputStates.size == 1) { "Transfer must have one input." }
        require(tx.outputStates.size == 1) { "Transfer must have one output." }

        val input = tx.inputsOfType<MyTokenState>().single()
        val output = tx.outputsOfType<MyTokenState>().single()

        require(input.amount == output.amount) { "Amount must not change." }
        require(input.owner != output.owner) { "Owner must change." }
    }

    interface Commands : CommandData {
        class Issue : Commands
        class Transfer : Commands
    }
}
