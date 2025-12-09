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
    // RupiahContract.kt

    private fun verifyTransfer(tx: LedgerTransaction, signers: Set<PublicKey>) {
        "Transfer must have exactly one input." using (tx.inputs.size == 1)

        // Boleh 1 (full transfer) atau 2 (partial transfer) output
        "Transfer must have one or two outputs." using (tx.outputs.size in 1..2)

        val input = tx.inputsOfType<RupiahState>().single()
        val outputs = tx.outputsOfType<RupiahState>()

        "There must be at least one RupiahState output." using outputs.isNotEmpty()

        // Issuer tidak boleh berubah di semua output
        "Issuer must not change." using outputs.all { it.issuer == input.issuer }

        val totalOutputAmount = outputs.sumOf { it.amount }
        "Total output amount must equal input amount." using (totalOutputAmount == input.amount)

        // Minimal ada 1 output yang owner-nya beda (kalau tidak, tidak ada transfer)
        "At least one output must change owner." using outputs.any { it.owner != input.owner }

        // Pemilik lama maksimal muncul di 1 output (kembalian)
        "Old owner can appear in at most one output." using (
                outputs.count { it.owner == input.owner } <= 1
                )

        // Semua owner yang terlibat harus sign (owner lama + semua owner baru)
        val owners = mutableSetOf(input.owner)
        owners.addAll(outputs.map { it.owner })

        "All owners must sign." using owners.all { it.owningKey in signers }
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
