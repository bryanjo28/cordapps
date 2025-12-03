package com.template.contracts

import com.template.states.RupiahState
import net.corda.core.contracts.CommandData
import net.corda.core.contracts.Contract
import net.corda.core.contracts.Requirements.using
import net.corda.core.contracts.requireSingleCommand
import net.corda.core.transactions.LedgerTransaction
import java.security.PublicKey

class RupiahContract : Contract {
    companion object {
        const val ID = "com.template.contracts.RupiahContract"
    }

    interface Commands : CommandData {
        class Issue : Commands
        class Transfer : Commands
        class Redeem : Commands
    }

    override fun verify(tx: LedgerTransaction) {
        val command = tx.commands.requireSingleCommand<Commands>()
        val signers = command.signers.toSet()

        when (command.value) {
            is Commands.Issue -> verifyIssue(tx, signers)
            is Commands.Transfer -> verifyTransfer(tx, signers)
            is Commands.Redeem -> verifyRedeem(tx, signers)
            else -> throw IllegalArgumentException("Unknown command.")
        }
    }

    // ===================== ISSUE ======================
    private fun verifyIssue(tx: LedgerTransaction, signers: Set<PublicKey>) {
        "Issue must have no inputs." using (tx.inputs.isEmpty())
        "Issue must have exactly one output." using (tx.outputs.size == 1)

        val out = tx.outputsOfType<RupiahState>().single()
        "Amount must be positive." using (out.amount > 0)
        "Issuer and owner must be different." using (out.issuer != out.owner)

        "Issuer must sign." using (out.issuer.owningKey in signers)
        "Owner must sign." using (out.owner.owningKey in signers)
    }

    // ===================== TRANSFER ======================
    private fun verifyTransfer(tx: LedgerTransaction, signers: Set<PublicKey>) {
        "Transfer must have exactly one input." using (tx.inputs.size == 1)
        "Transfer must have exactly one output." using (tx.outputs.size == 1)

        val input = tx.inputsOfType<RupiahState>().single()
        val output = tx.outputsOfType<RupiahState>().single()

        "Issuer must not change." using (input.issuer == output.issuer)
        "Amount must not change." using (input.amount == output.amount)
        "Owner must change." using (input.owner != output.owner)

        "Current owner must sign." using (input.owner.owningKey in signers)
        "New owner must sign." using (output.owner.owningKey in signers)
    }

    // ===================== REDEEM ======================
    private fun verifyRedeem(tx: LedgerTransaction, signers: Set<PublicKey>) {
        "Redeem must have at least one input." using (tx.inputs.isNotEmpty())
        "Redeem must have at most one output." using (tx.outputs.size <= 1)

        val inputs = tx.inputsOfType<RupiahState>()
        val totalInput = inputs.sumOf { it.amount }

        // Pastikan issuer dan owner sama di semua input
        val issuers = inputs.map { it.issuer }.toSet()
        val owners = inputs.map { it.owner }.toSet()
        "All inputs must have the same issuer." using (issuers.size == 1)
        "All inputs must have the same owner." using (owners.size == 1)

        val owner = owners.single()
        val issuer = issuers.single()

        // 🔒 Hanya owner (bukan issuer) boleh redeem
        "Only the owner (not the issuer) can initiate redemption." using (owner != issuer)

        val outputs = tx.outputsOfType<RupiahState>()
        if (outputs.isNotEmpty()) {
            val output = outputs.single()
            "Issuer must not change." using (output.issuer == issuer)
            "Owner must not change for remaining balance." using (output.owner == owner)
            "Output amount must be positive and less than total input." using (
                    output.amount in 1 until totalInput
                    )
        }

        // Semua pihak wajib tanda tangan
        "Owner must sign." using (owner.owningKey in signers)
        "Issuer must sign." using (issuer.owningKey in signers)
    }
}
