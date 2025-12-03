package com.template.states

import com.template.contracts.RupiahContract
import net.corda.core.contracts.BelongsToContract
import net.corda.core.contracts.ContractState
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party

@BelongsToContract(RupiahContract::class)
data class RupiahState(
    val amount: Int,
    val issuer: Party,
    val owner: Party
) : ContractState {

    override val participants: List<AbstractParty>
        get() = listOf(owner)   // ONLY OWNER is participant
}
