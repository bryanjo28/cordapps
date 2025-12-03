package com.template.flows

import co.paralleluniverse.fibers.Suspendable
import com.template.states.RupiahState
import net.corda.core.flows.StartableByRPC
import net.corda.core.flows.FlowLogic
import net.corda.core.node.services.Vault
import net.corda.core.node.services.vault.QueryCriteria

@StartableByRPC
class QueryBalanceFlow : FlowLogic<String>() {
    @Suspendable
    override fun call(): String {
        val criteria = QueryCriteria.VaultQueryCriteria(Vault.StateStatus.UNCONSUMED)
        val states = serviceHub.vaultService.queryBy(RupiahState::class.java, criteria).states
        val mine = states.filter { it.state.data.owner == ourIdentity }
        val total = mine.sumOf { it.state.data.amount }
        return "Balance for ${ourIdentity.name.organisation}: $total"
    }
}
