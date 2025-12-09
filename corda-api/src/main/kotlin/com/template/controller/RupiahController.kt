package com.template.api.controller

import com.template.flows.*
import com.template.states.RupiahState
import net.corda.core.contracts.StateRef
import net.corda.core.crypto.SecureHash
import net.corda.core.messaging.CordaRPCOps
import net.corda.core.transactions.SignedTransaction
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/rupiah")
class RupiahController(private val proxy: CordaRPCOps) {

//    // Issue uang baru (oleh issuer → owner)
//    @PostMapping("/issue")
//    fun issue(
//        @RequestParam amount: Int,
//        @RequestParam owner: String
//    ): ResponseEntity<String> {
//        val ownerParty = proxy.partiesFromName(owner, false).single()
//        val result = proxy.startFlowDynamic(IssueRupiahFlow::class.java, amount, ownerParty)
//            .returnValue.get()
//        return ResponseEntity.ok("✅ Issued ${result.id}")
//    }

    // Issue uang baru (oleh issuer → owner)
    @PostMapping("/issue")
    fun issue(
        @RequestParam amount: Int,
        @RequestParam owner: String
    ): ResponseEntity<Map<String, Any>> {

        val ownerParty = proxy.partiesFromName(owner, false).single()

        val result = proxy.startFlowDynamic(
            IssueRupiahFlow::class.java,
            amount,
            ownerParty
        ).returnValue.get()   // <-- result = IssueResult!

        return ResponseEntity.ok(
            mapOf(
                "status" to "success",
                "txId" to result.txId,
                "index" to result.index,
                "message" to "Issued successfully"
            )
        )
    }




    // Transfer kepemilikan
//    @PostMapping("/transfer")
//    fun transfer(
//        @RequestParam txHash: String,
//        @RequestParam index: Int,
//        @RequestParam newOwner: String
//    ): ResponseEntity<String> {
//        val stateRef = StateRef(SecureHash.parse(txHash), index)
//
//// ambil state dari vault milik node
//        val stateAndRef = proxy.vaultQuery(RupiahState::class.java).states
//            .firstOrNull { it.ref == stateRef }
//            ?: throw IllegalArgumentException("State dengan ref $stateRef tidak ditemukan di vault node ini")
//
//        val newOwnerParty = proxy.partiesFromName(newOwner, false).single()
//        val result = proxy.startFlowDynamic(TransferRupiahFlow::class.java, stateAndRef, newOwnerParty)
//            .returnValue.get()
//
//        return ResponseEntity.ok("🔁 Transferred ${result.id}")
//    }

    @PostMapping("/transfer")
    fun transfer(
        @RequestParam txHash: String,
        @RequestParam index: Int,
        @RequestParam newOwner: String,
        @RequestParam amount: Int          // ⬅️ jumlah yang mau ditransfer
    ): ResponseEntity<Map<String, Any>> {

        // 1. Validasi owner baru
        val newOwnerParty = proxy.partiesFromName(newOwner, false).singleOrNull()
            ?: return ResponseEntity.badRequest().body(
                mapOf(
                    "status" to "error",
                    "message" to "New owner '$newOwner' not found"
                )
            )

        // 2. Jalankan flow
        val result = try {
            proxy.startFlowDynamic(
                TransferRupiahFlow::class.java,
                txHash,
                index,
                newOwnerParty,
                amount                  // ⬅️ kirim amount ke flow
            ).returnValue.get()
        } catch (e: Exception) {
            return ResponseEntity.status(500).body(
                mapOf(
                    "status" to "error",
                    "message" to "Transfer failed: ${e.message}"
                )
            )
        }

        // 3. Response JSON ke FE
        // FE nanti pakai:
        //  - txId + newOwnerIndex  => buat txHash/index ketika bank penerima mau transfer lagi
        //  - txId + remainingOwnerIndex (kalau nggak null) => buat saldo sisa pemilik lama
        val responseBody = mutableMapOf<String, Any>(
            "status" to "success",
            "txId" to result.txId,
            "newOwnerIndex" to result.newOwnerIndex,
            "message" to "Transfer Success"
        )

        // kalau ada kembalian untuk owner lama, ikut dikirim
        result.remainingOwnerIndex?.let {
            responseBody["remainingOwnerIndex"] = it
        }

        return ResponseEntity.ok(responseBody)
    }


//    // Redeem (penebusan sebagian saldo)
//    @PostMapping("/redeem")
//    fun redeem(
//        @RequestParam amount: Int,
//        @RequestParam issuer: String
//    ): ResponseEntity<String> {
//        val matches = proxy.partiesFromName(issuer, false)
//        if (matches.isEmpty()) {
//            return ResponseEntity.badRequest().body("❌ Issuer '$issuer' not found in network map")
//        }
//
//        val issuerParty = matches.single()
//
//        val result = proxy.startFlowDynamic(RedeemRupiahFlow::class.java, amount, issuerParty)
//            .returnValue.get()
//
//        // ✅ Kembalikan txId ke FE
//        return ResponseEntity.ok("💰 Redeemed TX ID: ${result.id}")
//    }

//    @PostMapping("/redeem")
//    fun redeem(
//        @RequestParam amount: Int,
//        @RequestParam issuer: String
//    ): ResponseEntity<String> {
//
//        val matches = proxy.partiesFromName(issuer, false)
//        if (matches.isEmpty()) {
//            return ResponseEntity.badRequest()
//                .body("❌ Issuer '$issuer' not found in network map")
//        }
//
//        val issuerParty = matches.single()
//
//        // Jalankan flow dan dapatkan SignedTransaction
//        val result: SignedTransaction = proxy.startFlowDynamic(
//            RedeemRupiahFlow::class.java,
//            amount,
//            issuerParty
//        ).returnValue.get()
//
//        // Kembalikan TX ID ke FE
//        return ResponseEntity.ok("✅ Redeem Success — TX ID: ${result.id}")
//    }


    @PostMapping("/redeem")
    fun redeem(
        @RequestParam amount: Int,
        @RequestParam issuer: String
    ): ResponseEntity<Map<String, String>> {

        // 1. Validasi issuer
        val issuerParty = proxy.partiesFromName(issuer, false).singleOrNull()
            ?: return ResponseEntity.badRequest().body(
                mapOf(
                    "status" to "error",
                    "message" to "Issuer '$issuer' not found in network map"
                )
            )

        // 2. Jalankan Flow dan dapatkan SignedTransaction
        val signedTx = try {
            proxy.startFlowDynamic(
                RedeemRupiahFlow::class.java,
                amount,
                issuerParty
            ).returnValue.get()
        } catch (e: Exception) {
            return ResponseEntity.status(500).body(
                mapOf(
                    "status" to "error",
                    "message" to "Redeem failed: ${e.message}"
                )
            )
        }

        // 3. Berikan JSON response ke frontend
        return ResponseEntity.ok(
            mapOf(
                "status" to "success",
                "txId" to signedTx.id.toString(),
                "message" to "Redeem Success"
            )
        )
    }

    @GetMapping("/owner")
    fun owner(
        @RequestParam txHash: String,
        @RequestParam index: Int
    ): ResponseEntity<OwnerLookupResult> {

        val result = proxy.startFlowDynamic(
            OwnerLookupFlow::class.java,
            txHash,
            index
        ).returnValue.get()

        return ResponseEntity.ok(result)
    }



    // Query saldo milik node saat ini
    @GetMapping("/balance")
    fun balance(): ResponseEntity<String> {
        val result = proxy.startFlowDynamic(QueryBalanceFlow::class.java).returnValue.get()
        return ResponseEntity.ok("🏦 $result")
    }
}
