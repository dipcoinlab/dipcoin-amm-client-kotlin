# dipcoin-amm-client-kotlin
Kotlin Implementation of the dipcoin AMM Swap Client Library


## Quick Start


### Maven Dependency

```xml
<dependency>
    <groupId>io.dipcoin</groupId>
    <artifactId>sui4j</artifactId>
    <version>0.1.1</version>
</dependency>
```

It already meets basic on-chain requirements, but it is still in the refinement stage with frequent additions and modifications. 


### Gradle Dependency

```gradle
implementation 'io.dipcoin:sui4j:0.1.1'
```

### Initialize SDK

```kotlin
import io.dipcoin.sui.amm.client.AmmClient
import io.dipcoin.sui.amm.constant.AmmNetwork
import io.dipcoin.sui.protocol.SuiClient
import io.dipcoin.sui.protocol.http.HttpService

fun main() {
    // Initialize for mainnet
    val suiService = HttpService("https://fullnode.mainnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.MAINNET, suiClient)

    // Initialize for testnet
    val suiService2 = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient2 = SuiClient.build(suiService2)
    val ammClient2 = AmmClient(AmmNetwork.TESTNET, suiClient2)
}
```

## Core Features

### Liquidity Operations

#### Add Liquidity

Add liquidity to an existing pool with slippage protection:

```kotlin
import io.dipcoin.sui.amm.model.request.AddLiquidityParams
import java.math.BigInteger

fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)
    
    val params = AddLiquidityParams().apply {
        poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e"
        typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC"
        typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI"
        amountX = BigInteger.valueOf(1000000L)
        amountY = BigInteger.valueOf(1500000L)
        // slippage tolerance 1%
        slippage = BigInteger.valueOf(100L)
    }

    // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
    // gas limit 0.1 SUI (BigInteger.TEN.pow(8))
    val response = ammClient.addLiquidity(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
    // https://testnet.suivision.xyz/txblock/8XKvP3zqdEfo5CAaDwcpCkehkzoZ1mc8yGjnZLdJWV2U
    println("Response: $response")
}
```

#### Remove Liquidity

Remove liquidity from a pool:

```kotlin
import io.dipcoin.sui.amm.model.request.RemoveLiquidityParams
import java.math.BigInteger

fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    val params = RemoveLiquidityParams().apply {
        poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e"
        typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC"
        typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI"
        removeLpAmount = BigInteger.valueOf(1000000L)
        // slippage tolerance 1%
        slippage = BigInteger.valueOf(100L)
    }

    // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
    // gas limit 0.1 SUI (BigInteger.TEN.pow(8))
    val response = ammClient.removeLiquidity(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
    // https://testnet.suivision.xyz/txblock/81bDEnXXVJZBGiH1wBKHqYxDmeb7rGqzdjXwDKbxyNVr
    println("Response: $response")
}
```

### Swap Operations

#### Swap Exact Input

Swap an exact amount of input tokens for output tokens:

```kotlin
import io.dipcoin.sui.amm.model.request.SwapParams
import java.math.BigInteger

fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    val params = SwapParams().apply {
        poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e"
        typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI"
        typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC"
        amountIn = BigInteger.valueOf(1500000L)
        // slippage tolerance 1%
        slippage = BigInteger.valueOf(100L)
    }

    // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
    // gas limit 0.1 SUI (BigInteger.TEN.pow(8))
    val response = ammClient.swapExactXToY(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
    // https://testnet.suivision.xyz/txblock/ssBddYuiuNuTsGT94oy39pPiyYkrNJvuwbrQAXYmhwx
    println("Response: $response")
}
```

#### Swap Exact Output

Swap tokens for an exact amount of output tokens:

```kotlin
import io.dipcoin.sui.amm.model.request.SwapParams
import java.math.BigInteger

fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    val params = SwapParams().apply {
        poolId = "0xf2cddb6036ffc128430fefab738a34d0ecb147ac28f25c64cfd9039a945e904e"
        typeY = "0x0000000000000000000000000000000000000000000000000000000000000002::sui::SUI"
        typeX = "0x5c68f3d2ebfd711454da300d6abf3c7254dc9333cd138cdc68e158ebffd24483::coins::USDC"
        amountOut = BigInteger.valueOf(1500000L)
        // slippage tolerance 1%
        slippage = BigInteger.valueOf(100L)
    }

    // gas price 1000 (For dynamic queries, please refer to the `getReferenceGasPrice()` method in `SuiClient`)
    // gas limit 0.1 SUI (BigInteger.TEN.pow(8))
    val response = ammClient.swapXToExactY(params, WalletKey.suiKeyPair, 1000L, BigInteger.TEN.pow(8))
    // https://testnet.suivision.xyz/txblock/CnAtv9CNe8khoaQrxHdishREc6ZX7sMosA3zsVnwPbBT
    println("Response: $response")
}
```

### Query Functions

#### Get Pool Information

```kotlin
fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    val pool = ammClient.getPool("YOUR_POOL_ID")
    println("pool: $pool")
}
```

#### Get Pool ID

Get pool ID for a token pair:

```kotlin
fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    val poolId = ammClient.getPoolId("0x...::usdc::USDC", "0x...::wsol::WSOL")
    println("poolId: $poolId")
}
```

#### Get Global Configuration

```kotlin
fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    val global = ammClient.getGlobal()
    println("global: $global")
}
```

### Split Coins

Split a specified amount from available coins. This is typically used internally by the SDK but can also be used directly if needed:

```kotlin
import io.dipcoin.sui.bcs.types.transaction.ProgrammableTransaction
import java.math.BigInteger

fun main() {
    val suiService = HttpService("https://fullnode.testnet.sui.io:443") // Optional custom RPC
    val suiClient = SuiClient.build(suiService)
    val ammClient = AmmClient(AmmNetwork.TESTNET, suiClient)

    // split is not a Sui coin
    val address = "0x123"
    val coinType = "0x...::usdc::USDC"
    val amount = BigInteger("1000")
    val programmableTx = ProgrammableTransaction()
    val index = ammClient.splitCoin(programmableTx, address, coinType, amount)
    println("programmableTx: $programmableTx")

    // split Sui
    val amount2 = BigInteger("1000")
    val programmableTx2 = ProgrammableTransaction()
    val index2 = ammClient.splitSui(programmableTx2, amount2)
    println("programmableTx: $programmableTx2")
}
```

The method will:

1. Query available coins of the specified type
2. Merge multiple coins if necessary
3. Split the requested amount
4. Return the split coin reference

Example usage within a custom transaction:

```kotlin
import io.dipcoin.sui.amm.constant.SwapConstant
import io.dipcoin.sui.amm.utils.MathUtil
import io.dipcoin.sui.amm.utils.PackageUtil
import io.dipcoin.sui.bcs.PureBcs
import io.dipcoin.sui.bcs.TypeTagSerializer
import io.dipcoin.sui.bcs.types.arg.call.CallArgPure
import io.dipcoin.sui.bcs.types.transaction.Argument
import io.dipcoin.sui.bcs.types.transaction.Command
import io.dipcoin.sui.bcs.types.transaction.ProgrammableMoveCall
import io.dipcoin.sui.bcs.types.transaction.ProgrammableTransaction
import io.dipcoin.sui.client.TransactionBuilder
import java.math.BigInteger

fun customSwapTransaction(
    ammClient: AmmClient,
    suiClient: SuiClient,
    params: SwapParams,
    suiKeyPair: SuiKeyPair,
    gasPrice: Long,
    gasBudget: BigInteger
): SuiTransactionBlockResponse {
    val address = suiKeyPair.address()

    val amountIn = params.amountIn!!
    val slippage = params.slippage

    val poolId = params.poolId!!
    val pool = ammClient.getPool(params.poolId!!)

    val typeX = params.typeX!!
    val orderType = PackageUtil.orderType(typeX, params.typeY!!)
    val isSwap = orderType[0] != typeX
    val balanceX = if (isSwap) pool.balY!! else pool.balX!!
    val balanceY = if (isSwap) pool.balX!! else pool.balY!!
    val amountOut = MathUtil.getAmountOut(pool.feeRate!!, amountIn, balanceX, balanceY)

    val amountOutMin = MathUtil.getSlippageAmount(amountOut, slippage)
    val functionName = if (isSwap) SwapConstant.SWAP_EXACT_Y_TO_X else SwapConstant.SWAP_EXACT_X_TO_Y

    val programmableTx = ProgrammableTransaction()

    var suiUse = BigInteger.ZERO
    val splitIndex = if (typeX == SwapConstant.COIN_TYPE_SUI) {
        // split Sui
        suiUse = amountIn
        ammClient.splitSui(programmableTx, amountIn)
    } else {
        // split is not a Sui coin
        ammClient.splitCoin(programmableTx, address, typeX, amountIn)
    }

    val typeTags = mutableListOf(
        TypeTagSerializer.parseFromStr(orderType[0], true),
        TypeTagSerializer.parseFromStr(orderType[1], true)
    )

    val moveCall = ProgrammableMoveCall(
        ammClient.ammConfig.packageId,
        "router",
        functionName,
        typeTags,
        listOf(
            Argument.ofInput(programmableTx.addInput(ammClient.getSharedObject(ammClient.ammConfig.globalId, false))),
            Argument.ofInput(programmableTx.addInput(ammClient.getSharedObject(poolId, true))),
            Argument.NestedResult(splitIndex, 0),
            Argument.ofInput(programmableTx.addInput(
                CallArgPure(amountOutMin.toLong(), PureBcs.BasePureType.U64)))
        )
    )

    val depositMoveCallCommand = Command.MoveCall(moveCall)
    programmableTx.addCommands(listOf(depositMoveCallCommand))

    return try {
        // Sign and execute the transaction
        TransactionBuilder.sendTransaction(
            suiClient, 
            programmableTx, 
            suiKeyPair, 
            TransactionBuilder.buildGasData(suiClient, address, gasPrice, gasBudget, suiUse)
        )
    } catch (e: Exception) {
        throw AmmException(e.message ?: "")
    }
}
```

Error handling:

- Throws if no coins are available
- Throws if total balance is insufficient
- Throws if coin operations fail

## Types

### Pool Interface

```kotlin
data class Pool(
    /** Pool ID */
    var id: String? = null,
    
    /** Token X balance */
    @JsonProperty("bal_x")
    var balX: BigInteger? = null,
    
    /** Token Y balance */
    @JsonProperty("bal_y")
    var balY: BigInteger? = null,

    /** Accumulated fee balance for token X */
    @JsonProperty("fee_bal_x")
    var feeBalX: BigInteger? = null,

    /** Accumulated fee balance for token Y */
    @JsonProperty("fee_bal_y")
    var feeBalY: BigInteger? = null,

    /** Total LP token supply */
    @JsonProperty("lp_supply")
    var lpSupply: BigInteger? = null,

    /** Pool fee rate */
    @JsonProperty("fee_rate")
    var feeRate: BigInteger? = null,

    /** Minimum liquidity required when first adding liquidity,will leave 1000 */
    @JsonProperty("min_liquidity")
    var minLiquidity: BigInteger? = null,

    /** Minimum LP amount required for adding liquidity */
    @JsonProperty("min_add_liquidity_lp_amount")
    var minAddLiquidityLpAmount: BigInteger? = null
)
```

### Global Interface

```kotlin
data class Global(
    /** Global config ID */
    var id: String? = null,

    /** Whether protocol is paused */
    @JsonProperty("has_paused")
    var hasPaused: Boolean = false,

    /** Whether protocol fee is enabled */
    @JsonProperty("is_open_protocol_fee")
    var isOpenProtocolFee: Boolean = false
)
```

## Constants

### Default Values

- Default slippage tolerance: 5% `BigInteger("500")`
- Maximum fee rate: 1% `BigInteger.ONE`

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.