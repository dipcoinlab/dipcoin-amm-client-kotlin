/*
 * Copyright 2025 Dipcoin LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");you may not use this file except in compliance with
 * the License.You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,software distributed under the License is distributed on
 * an "AS IS" BASIS,WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.See the License for the
 * specific language governing permissions and limitations under the License.
 */

package io.dipcoin.sui.amm

import io.dipcoin.sui.amm.client.AmmClient
import io.dipcoin.sui.amm.config.IntervalExtension
import io.dipcoin.sui.amm.constant.AmmNetwork
import io.dipcoin.sui.amm.model.request.AddLiquidityParams
import io.dipcoin.sui.amm.model.request.RemoveLiquidityParams
import io.dipcoin.sui.amm.model.request.SwapParams
import io.dipcoin.sui.amm.wallet.WalletKey
import io.dipcoin.sui.crypto.Ed25519KeyPair
import io.dipcoin.sui.protocol.SuiClient
import io.dipcoin.sui.protocol.SuiService
import io.dipcoin.sui.protocol.http.HttpService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.slf4j.LoggerFactory
import java.math.BigInteger

/**
 * @author : Same
 * @datetime : 2025/10/6 18:19
 * @Description :
 */
@ExtendWith(IntervalExtension::class)
class AmmClientTest {
    private lateinit var suiService: SuiService
    private lateinit var suiClient: SuiClient
    private lateinit var ammClient: AmmClient

    @BeforeEach
    protected fun setUp() {
        this.suiService = HttpService(TEST_URL)
        this.suiClient = SuiClient.build(suiService)
        this.ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)
    }

    // --------------------- write API ---------------------

    @Test
    @Tag("suite")
    fun testAddLiquidity() {
        val params = AddLiquidityParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            amountX = BigInteger.valueOf(1000000L),
            amountY = BigInteger.valueOf(1500000L),
            // slippage tolerance 1%
            slippage = BigInteger.valueOf(100L)
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.addLiquidity(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/8XKvP3zqdEfo5CAaDwcpCkehkzoZ1mc8yGjnZLdJWV2U
        log.info("Response: {}", response)
    }

    @Test
    @Tag("suite")
    fun testAddLiquidityFlip() {
        val params = AddLiquidityParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeY = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            typeX = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            amountX = BigInteger.valueOf(1000000L),
            amountY = BigInteger.valueOf(1500000L),
            // slippage tolerance 1%
            slippage = BigInteger.valueOf(100L)
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.addLiquidity(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/4foJEuozTbtezmYgpBo6YEUmNHidRhWJFRqdAdJspj43
        log.info("Response: {}", response)
    }

    @Test
    @Tag("suite")
    fun testRemoveLiquidity() {
        val params = RemoveLiquidityParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            removeLpAmount = BigInteger.valueOf(1000000L),
            // slippage tolerance 1%
            slippage = BigInteger.valueOf(100L)
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.removeLiquidity(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/81bDEnXXVJZBGiH1wBKHqYxDmeb7rGqzdjXwDKbxyNVr
        log.info("Response: {}", response)
    }

    @Test
    @Tag("suite")
    fun testSwapExactXToY() {
        val params = SwapParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            amountIn = BigInteger.valueOf(1500000L),
            // slippage tolerance 1%
            slippage = BigInteger.valueOf(100L)
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.swapExactXToY(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/ssBddYuiuNuTsGT94oy39pPiyYkrNJvuwbrQAXYmhwx
        log.info("Response: {}", response)
    }

    @Test
    @Tag("suite")
    fun testSwapExactXToYFlip() {
        val params = SwapParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeX = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            typeY = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            amountIn = BigInteger.valueOf(1500000L),
            // slippage tolerance 1%
            slippage = BigInteger.valueOf(100L)
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.swapExactXToY(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/5EtqpJgz7QYyiZwTotiPbfuMqpAvqNqgWFFUsmJVAXAV
        log.info("Response: {}", response)
    }

    @Test
    @Tag("suite")
    fun testSwapXToExactY() {
        val params = SwapParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeX = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            typeY = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            amountOut = BigInteger.valueOf(1500000L),
            slippage = BigInteger.valueOf(100L)
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.swapXToExactY(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/CnAtv9CNe8khoaQrxHdishREc6ZX7sMosA3zsVnwPbBT
        log.info("Response: {}", response)
    }

    @Test
    @Tag("suite")
    fun testSwapXToExactYFlip() {
        val params = SwapParams(
            poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
            typeX = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
            typeY = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
            amountOut = BigInteger.valueOf(1500000L),
            // slippage tolerance 1%
            slippage = BigInteger.valueOf(100L),
        )

        // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
        // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
        val response = ammClient.swapXToExactY(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
        // https://testnet.suivision.xyz/txblock/5txqLSyVXgwwfZrVoQVjMe5ocwzP5GBLebfWmFGZTd9C
        log.info("Response: {}", response)
    }

    companion object {
        const val TEST_URL = "https://fullnode.testnet.sui.io:443"
        //        const val TEST_URL = "https://fullnode.mainnet.sui.io:443"
        //    const val TEST_URL = "https://rpc-testnet.suiscan.xyz/"
        //    const val TEST_URL = "https://rpc-mainnet.suiscan.xyz/"

        /**
         * Whether write operations are on-chain.
         */
        const val ENABLE_SEND = false

        private val log = LoggerFactory.getLogger(AmmClientTest::class.java)

        @JvmStatic
        fun main(args: Array<String>) {
            val suiService = HttpService("https://fullnode.testnet.sui.io:443")
            val suiClient = SuiClient.build(suiService)
            val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

            val params = SwapParams(
                poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e",
                typeX = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI",
                typeY = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC",
                amountIn = BigInteger.valueOf(1500000L),
                // slippage tolerance 1%
                slippage = BigInteger.valueOf(100L)
            )

            // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
            // gas limit 0.1 SUI (BigInteger.TEN.pow(8))1000
            val response = ammClient.swapExactXToY(params, Ed25519KeyPair.decodeHex("xxx"), 1000L, BigInteger.TEN.pow(8))
            // https://testnet.suivision.xyz/txblock/5EtqpJgz7QYyiZwTotiPbfuMqpAvqNqgWFFUsmJVAXAV
            println("Response: $response")
        }
    }
}

