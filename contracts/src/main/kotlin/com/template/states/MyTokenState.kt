package com.template.states

import com.template.contracts.MyTokenContract
import net.corda.core.contracts.ContractState
import net.corda.core.contracts.BelongsToContract
import net.corda.core.identity.Party

@BelongsToContract(MyTokenContract::class)
data class MyTokenState(
    val amount: Int,
    val owner: Party
) : ContractState {
    override val participants = listOf(owner)
}
