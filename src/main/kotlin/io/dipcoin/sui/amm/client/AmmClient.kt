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

package io.dipcoin.sui.amm.client

import io.dipcoin.sui.amm.constant.AmmNetwork
import io.dipcoin.sui.amm.constant.SwapConstant
import io.dipcoin.sui.amm.exception.AmmException
import io.dipcoin.sui.amm.model.AmmConfig
import io.dipcoin.sui.amm.model.request.AddLiquidityParams
import io.dipcoin.sui.amm.model.request.RemoveLiquidityParams
import io.dipcoin.sui.amm.model.request.SwapParams
import io.dipcoin.sui.amm.model.response.Global
import io.dipcoin.sui.amm.model.response.Pool
import io.dipcoin.sui.amm.utils.MathUtil
import io.dipcoin.sui.amm.utils.PackageUtil
import io.dipcoin.sui.bcs.PureBcs
import io.dipcoin.sui.bcs.TypeTagSerializer
import io.dipcoin.sui.bcs.types.arg.call.CallArgObjectArg
import io.dipcoin.sui.bcs.types.arg.call.CallArgPure
import io.dipcoin.sui.bcs.types.arg.`object`.ObjectArgImmOrOwnedObject
import io.dipcoin.sui.bcs.types.gas.SuiObjectRef
import io.dipcoin.sui.bcs.types.tag.TypeTag
import io.dipcoin.sui.bcs.types.transaction.Argument
import io.dipcoin.sui.bcs.types.transaction.Command
import io.dipcoin.sui.bcs.types.transaction.ProgrammableMoveCall
import io.dipcoin.sui.bcs.types.transaction.ProgrammableTransaction
import io.dipcoin.sui.client.CommandBuilder
import io.dipcoin.sui.client.QueryBuilder
import io.dipcoin.sui.client.TransactionBuilder
import io.dipcoin.sui.crypto.SuiKeyPair
import io.dipcoin.sui.model.coin.Coin
import io.dipcoin.sui.model.extended.DynamicFieldName
import io.dipcoin.sui.model.move.kind.data.MoveObject
import io.dipcoin.sui.model.move.kind.struct.MoveStructMap
import io.dipcoin.sui.model.move.kind.struct.MoveStructObject
import io.dipcoin.sui.model.`object`.ObjectDataOptions
import io.dipcoin.sui.model.transaction.SuiTransactionBlockResponse
import io.dipcoin.sui.protocol.SuiClient
import io.dipcoin.sui.protocol.http.HttpService
import io.dipcoin.sui.protocol.http.request.GetDynamicFieldObject
import io.dipcoin.sui.pyth.exception.PythException
import java.io.IOException
import java.math.BigInteger
import java.util.concurrent.ConcurrentHashMap

/**
 * @author : Same
 * @datetime : 2025/10/5 11:00
 * @Description : amm client
 */
class AmmClient {
    private val ammConfig: AmmConfig
    private val suiClient: SuiClient

    constructor(ammNetwork: AmmNetwork) {
        this.ammConfig = ammNetwork.getConfig()
        this.suiClient = SuiClient.build(HttpService(ammConfig.suiRpc))
    }

    constructor(ammNetwork: AmmNetwork, suiClient: SuiClient) {
        this.ammConfig = ammNetwork.getConfig()
        this.suiClient = suiClient
    }

    // ------------------------- write API -------------------------

    /**
     * Add liquidity to a pool
     * @param params Parameters for adding liquidity
     * @param suiKeyPair The keypair for signing the transaction
     * @param gasPrice gas price
     * @param gasBudget gas limit
     * @returns SuiTransactionBlockResponse
     */
    fun addLiquidity(params: AddLiquidityParams, suiKeyPair: SuiKeyPair<*>, gasPrice: Long, gasBudget: BigInteger): SuiTransactionBlockResponse {
        val address = suiKeyPair.address()

        // Validate input parameters
        MathUtil.validateAmount(params.amountX)
        MathUtil.validateAmount(params.amountY)
        val slippage = params.slippage
        MathUtil.validateSlippage(slippage)

        // Fetch current pool and global state
        val poolId = params.poolId!!
        val pool = this.getPool(poolId)

        // Sort token types and determine swap direction
        val orderType = PackageUtil.orderType(params.typeX!!, params.typeY!!)
        val typeX = orderType[0]
        val typeY = orderType[1]
        val isSwap = typeX != params.typeX
        val amountX = if (isSwap) params.amountY!! else params.amountX!!
        val amountY = if (isSwap) params.amountX!! else params.amountY!!
        val balX = pool.balX!!
        val balY = pool.balY!!

        val calcOptimalCoinValues = MathUtil.calcOptimalCoinValues(amountX, amountY, balX, balY)
        val coinXDesired = calcOptimalCoinValues[0]
        val coinYDesired = calcOptimalCoinValues[1]
        val expectedLp = MathUtil.getExpectedLiquidityAmount(coinXDesired, coinYDesired, balX, balY, pool.lpSupply!!)

        val minAddLiquidityLpAmount = pool.minAddLiquidityLpAmount!!
        if (expectedLp < minAddLiquidityLpAmount) {
            throw AmmException("add liquidity too little, expectedLp: $expectedLp is less than min_add_liquidity_lp_amount: $minAddLiquidityLpAmount")
        }

        val coinXMin = MathUtil.getSlippageAmount(coinXDesired, slippage)
        val coinYMin = MathUtil.getSlippageAmount(coinYDesired, slippage)

        // Build transaction to split coins and add liquidity
        val programmableTx = ProgrammableTransaction()

        var suiUse = BigInteger.ZERO
        val splitIndexX: Int
        if (typeX == SwapConstant.COIN_TYPE_SUI) {
            splitIndexX = this.splitSui(programmableTx, amountX)
            suiUse = amountX
        } else {
            splitIndexX = this.splitCoin(programmableTx, address, typeX, amountX)
        }
        val splitIndexY: Int
        if (typeY == SwapConstant.COIN_TYPE_SUI) {
            splitIndexY = this.splitSui(programmableTx, amountY)
            suiUse = amountY
        } else {
            splitIndexY = this.splitCoin(programmableTx, address, typeY, amountY)
        }

        // Type tags
        val typeTags = mutableListOf<TypeTag>()
        typeTags.add(TypeTagSerializer.parseFromStr(orderType[0], true))
        typeTags.add(TypeTagSerializer.parseFromStr(orderType[1], true))

        val moveCall = ProgrammableMoveCall(
            ammConfig.packageId,
            MODULE,
            SwapConstant.ADD_LIQUIDITY,
            typeTags,
            listOf(
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(this.ammConfig.globalId, false))),
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(poolId, true))),
                Argument.NestedResult(splitIndexX, 0),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(coinXMin.toLong(), PureBcs.BasePureType.U64))),
                Argument.NestedResult(splitIndexY, 0),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(coinYMin.toLong(), PureBcs.BasePureType.U64)))
            )
        )

        // Command
        val depositMoveCallCommand = Command.MoveCall(moveCall)
        val commands = listOf(depositMoveCallCommand)
        programmableTx.addCommands(commands)

        return try {
            TransactionBuilder.sendTransaction(suiClient, programmableTx, suiKeyPair, TransactionBuilder.buildGasData(suiClient, address, gasPrice, gasBudget, suiUse))
        } catch (e: IOException) {
            throw AmmException(e.message ?: "")
        }
    }

    /**
     * Remove liquidity from a pool
     * @param params Parameters for removing liquidity
     * @param suiKeyPair The keypair for signing the transaction
     * @param gasPrice gas price
     * @param gasBudget gas limit
     * @returns SuiTransactionBlockResponse
     */
    fun removeLiquidity(params: RemoveLiquidityParams, suiKeyPair: SuiKeyPair<*>, gasPrice: Long, gasBudget: BigInteger): SuiTransactionBlockResponse {
        val address = suiKeyPair.address()

        // Validate input parameters
        val removeLpAmount = params.removeLpAmount!!
        MathUtil.validateAmount(removeLpAmount)
        val slippage = params.slippage!!
        // Calculate minimum acceptable amounts with slippage protection
        MathUtil.validateSlippage(slippage)

        // Get LP token type based on sorted token types
        val lpType = PackageUtil.getLpType(this.ammConfig.packageId, params.typeX!!, params.typeY!!)
        val typeX = lpType[0]
        val typeY = lpType[1]

        // Fetch current pool and global state
        val poolId = params.poolId!!
        val pool = this.getPool(poolId)

        val minRemoveLiquidityLpAmount = pool.minAddLiquidityLpAmount!! / BigInteger.TEN
        if (removeLpAmount < minRemoveLiquidityLpAmount) {
            throw AmmException("removeLpAmount: $removeLpAmount is less than min_remove_liquidity_lp_amount: $minRemoveLiquidityLpAmount")
        }

        // Build transaction to split coins and remove liquidity
        val programmableTx = ProgrammableTransaction()
        val index = this.splitCoin(programmableTx, address, lpType[2], removeLpAmount)
        val balX = pool.balX!!
        val balY = pool.balY!!
        val lpSupply = pool.lpSupply!!
        val coinXOut = MathUtil.mulDiv(balX, removeLpAmount, lpSupply)
        val coinYOut = MathUtil.mulDiv(balY, removeLpAmount, lpSupply)
        val coinXMin = MathUtil.getSlippageAmount(coinXOut, slippage)
        val coinYMin = MathUtil.getSlippageAmount(coinYOut, slippage)

        // Type tags
        val typeTags = mutableListOf<TypeTag>()
        typeTags.add(TypeTagSerializer.parseFromStr(typeX, true))
        typeTags.add(TypeTagSerializer.parseFromStr(typeY, true))

        val moveCall = ProgrammableMoveCall(
            ammConfig.packageId,
            MODULE,
            SwapConstant.REMOVE_LIQUIDITY,
            typeTags,
            listOf(
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(this.ammConfig.globalId, false))),
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(poolId, true))),
                Argument.NestedResult(index, 0),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(removeLpAmount.toLong(), PureBcs.BasePureType.U64))),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(coinXMin.toLong(), PureBcs.BasePureType.U64))),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(coinYMin.toLong(), PureBcs.BasePureType.U64)))
            )
        )

        // Command
        val depositMoveCallCommand = Command.MoveCall(moveCall)
        val commands = listOf(depositMoveCallCommand)
        programmableTx.addCommands(commands)

        return try {
            TransactionBuilder.sendTransaction(suiClient, programmableTx, suiKeyPair, TransactionBuilder.buildGasData(suiClient, address, gasPrice, gasBudget))
        } catch (e: IOException) {
            throw AmmException(e.message ?: "")
        }
    }

    /**
     * Swap an exact amount of token X for token Y
     * @param params Swap parameters including amountIn and optional slippage
     * @param suiKeyPair The keypair for signing the transaction
     * @param gasPrice gas price
     * @param gasBudget gas limit
     * @returns SuiTransactionBlockResponse
     */
    fun swapExactXToY(params: SwapParams, suiKeyPair: SuiKeyPair<*>, gasPrice: Long, gasBudget: BigInteger): SuiTransactionBlockResponse {
        val address = suiKeyPair.address()

        // Validate input parameters
        val amountIn = params.amountIn!!
        MathUtil.validateAmount(amountIn)
        val slippage = params.slippage
        MathUtil.validateSlippage(slippage)

        // Fetch current pool and global state
        val poolId = params.poolId!!
        val pool = this.getPool(params.poolId!!)

        // Sort token types and determine swap direction
        val typeX = params.typeX!!
        val orderType = PackageUtil.orderType(typeX, params.typeY!!)
        val isSwap = orderType[0] != typeX
        val balanceX = if (isSwap) pool.balY!! else pool.balX!!
        val balanceY = if (isSwap) pool.balX!! else pool.balY!!
        val amountOut = MathUtil.getAmountOut(pool.feeRate!!, amountIn, balanceX, balanceY)

        val amountOutMin = MathUtil.getSlippageAmount(amountOut, slippage)
        val functionName = if (isSwap) SwapConstant.SWAP_EXACT_Y_TO_X else SwapConstant.SWAP_EXACT_X_TO_Y

        val programmableTx = ProgrammableTransaction()

        val splitIndex: Int
        var suiUse = BigInteger.ZERO
        if (typeX == SwapConstant.COIN_TYPE_SUI) {
            splitIndex = this.splitSui(programmableTx, amountIn)
            suiUse = amountIn
        } else {
            splitIndex = this.splitCoin(programmableTx, address, typeX, amountIn)
        }

        // Type tags
        val typeTags = mutableListOf<TypeTag>()
        typeTags.add(TypeTagSerializer.parseFromStr(orderType[0], true))
        typeTags.add(TypeTagSerializer.parseFromStr(orderType[1], true))

        val moveCall = ProgrammableMoveCall(
            ammConfig.packageId,
            MODULE,
            functionName,
            typeTags,
            listOf(
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(this.ammConfig.globalId, false))),
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(poolId, true))),
                Argument.NestedResult(splitIndex, 0),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(amountOutMin.toLong(), PureBcs.BasePureType.U64)))
            )
        )

        // Command
        val depositMoveCallCommand = Command.MoveCall(moveCall)
        val commands = listOf(depositMoveCallCommand)
        programmableTx.addCommands(commands)

        return try {
            TransactionBuilder.sendTransaction(suiClient, programmableTx, suiKeyPair, TransactionBuilder.buildGasData(suiClient, address, gasPrice, gasBudget, suiUse))
        } catch (e: IOException) {
            throw AmmException(e.message ?: "")
        }
    }

    /**
     * Swap token X for an exact amount of token Y
     * @param params Swap parameters including amountOut and optional slippage
     * @param suiKeyPair The keypair for signing the transaction
     * @param gasPrice gas price
     * @param gasBudget gas limit
     * @returns SuiTransactionBlockResponse
     */
    fun swapXToExactY(params: SwapParams, suiKeyPair: SuiKeyPair<*>, gasPrice: Long, gasBudget: BigInteger): SuiTransactionBlockResponse {
        val address = suiKeyPair.address()

        // Validate input parameters
        MathUtil.validateAmount(params.amountOut)
        val slippage = params.slippage
        MathUtil.validateSlippage(slippage)

        // Fetch current pool and global state
        val poolId = params.poolId!!
        val pool = this.getPool(params.poolId!!)

        // Sort token types and determine swap direction
        val typeX = params.typeX!!
        val orderType = PackageUtil.orderType(typeX, params.typeY!!)
        val isSwap = orderType[0] != params.typeX
        val balanceX = if (isSwap) pool.balY!! else pool.balX!!
        val balanceY = if (isSwap) pool.balX!! else pool.balY!!
        val amountIn = MathUtil.getAmountIn(pool.feeRate!!, params.amountOut!!, balanceX, balanceY)

        val amountInMax = amountIn * SwapConstant.SLIPPAGE_SCALE / (SwapConstant.SLIPPAGE_SCALE - slippage)
        val functionName = if (isSwap) SwapConstant.SWAP_Y_TO_EXACT_X else SwapConstant.SWAP_X_TO_EXACT_Y

        val programmableTx = ProgrammableTransaction()

        val splitIndex: Int
        var suiUse = BigInteger.ZERO
        if (typeX == SwapConstant.COIN_TYPE_SUI) {
            splitIndex = this.splitSui(programmableTx, amountInMax)
            suiUse = amountInMax
        } else {
            splitIndex = this.splitCoin(programmableTx, address, typeX, amountInMax)
        }

        // Type tags
        val typeTags = mutableListOf<TypeTag>()
        typeTags.add(TypeTagSerializer.parseFromStr(orderType[0], true))
        typeTags.add(TypeTagSerializer.parseFromStr(orderType[1], true))

        val moveCall = ProgrammableMoveCall(
            ammConfig.packageId,
            MODULE,
            functionName,
            typeTags,
            listOf(
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(this.ammConfig.globalId, false))),
                Argument.ofInput(programmableTx.addInput(this.getSharedObject(poolId, true))),
                Argument.NestedResult(splitIndex, 0),
                Argument.ofInput(programmableTx.addInput(
                    CallArgPure(params.amountOut!!.toLong(), PureBcs.BasePureType.U64)))
            )
        )

        // Command
        val depositMoveCallCommand = Command.MoveCall(moveCall)
        val commands = listOf(depositMoveCallCommand)
        programmableTx.addCommands(commands)

        return try {
            TransactionBuilder.sendTransaction(suiClient, programmableTx, suiKeyPair, TransactionBuilder.buildGasData(suiClient, address, gasPrice, gasBudget, suiUse))
        } catch (e: IOException) {
            throw AmmException(e.message ?: "")
        }
    }

    /**
     * Split a specified amount of coins from the owner's balance
     * @param programmableTx
     * @param type The coin type (format: packageId::module::struct)
     * @param amount The amount to split
     * @returns ProgrammableTransaction index
     */
    fun splitCoin(programmableTx: ProgrammableTransaction, owner: String, type: String, amount: BigInteger): Int {
        // Query available coins of specified type
        val coinList = QueryBuilder.getCoins(suiClient, owner, type)
        if (coinList == null || coinList.isEmpty()) {
            throw AmmException("No $type coins available")
        }

        // Select and accumulate coins until target amount is reached
        var balanceOf = BigInteger.ZERO
        val selected = mutableListOf<Coin>()
        for (coin in coinList) {
            val balance = coin.balance
            val tmpAmount = balanceOf + balance
            balanceOf = tmpAmount
            selected.add(coin)
            if (tmpAmount >= amount) {
                break
            }
        }

        val size = selected.size
        val totalAmount = balanceOf
        if (balanceOf < totalAmount) {
            throw AmmException("$type balance is not enough, current total balance: $totalAmount")
        }

        // Merge multiple coins if necessary
        val first = coinList.first()
        val objectId = first.coinObjectId
        val version = first.version
        val digest = first.digest
        if (size > 1) {
            val sources = mutableListOf<Argument>()
            val remainingCoins = coinList.toMutableList()
            remainingCoins.removeFirst()
            for (coin in remainingCoins) {
                val dataObjectId = coin.coinObjectId
                sources.add(Argument.ofInput(programmableTx.addInput(CallArgObjectArg(ObjectArgImmOrOwnedObject(SuiObjectRef(
                    dataObjectId, coin.version, coin.digest))))))
            }
            val mergeCoins = Command.MergeCoins(Argument.ofInput(programmableTx.addInput(CallArgObjectArg(ObjectArgImmOrOwnedObject(SuiObjectRef(
                objectId, version, digest))))), sources)
            programmableTx.addCommand(mergeCoins)
        }
        programmableTx.addCommand(
            CommandBuilder.splitCoins(
                Argument.ofInput(programmableTx.addInput(CallArgObjectArg(ObjectArgImmOrOwnedObject(SuiObjectRef(
                    objectId, version, digest))))),
                listOf(Argument.ofInput(programmableTx.addInput(
                    CallArgPure(amount.toLong(), PureBcs.BasePureType.U64))))))
        return programmableTx.commandsSize - 1
    }

    /**
     * Split a specified amount of coins from the owner's balance
     * @param programmableTx
     * @param amount The amount to split
     * @returns ProgrammableTransaction index
     */
    fun splitSui(programmableTx: ProgrammableTransaction, amount: BigInteger): Int {
        programmableTx.addCommand(
            CommandBuilder.splitCoins(
                listOf(Argument.ofInput(programmableTx.addInput(
                    CallArgPure(amount.toLong(), PureBcs.BasePureType.U64))))))
        return programmableTx.commandsSize - 1
    }

    // ------------------------- read API -------------------------

    /**
     * Get pool information
     * @param poolId The ID of the pool to query
     * @returns Pool information response
     */
    fun getPool(poolId: String): Pool {
        val objectData = QueryBuilder.getObjectData(suiClient, poolId, ObjectDataOptions.contentAndTypeTrue())
        val content = objectData.content as MoveObject
        val fields = content.fields as MoveStructMap
        val values = fields.values

        val pool = Pool()
        pool.balX = BigInteger(values["bal_x"]!!.value.toString())
        pool.balY = BigInteger(values["bal_y"]!!.value.toString())
        pool.feeBalX = BigInteger(values["fee_bal_x"]!!.value.toString())
        pool.feeBalY = BigInteger(values["fee_bal_y"]!!.value.toString())
        pool.feeRate = BigInteger(values["fee_rate"]!!.value.toString())
        val idMap = values["id"]!!.value as Map<*, *>
        pool.id = idMap["id"] as String
        val lpSupplyMap = (values["lp_supply"]!!.value as MoveStructObject).fields
        pool.lpSupply = BigInteger(lpSupplyMap["value"]!!.value.toString())
        pool.minAddLiquidityLpAmount = BigInteger(values["min_add_liquidity_lp_amount"]!!.value.toString())
        pool.minLiquidity = BigInteger(values["min_liquidity"]!!.value.toString())
        return pool
    }

    /**
     * Get global configuration information
     * @returns Global configuration response
     */
    fun getGlobal(): Global {
        val objectData = QueryBuilder.getObjectData(suiClient, ammConfig.globalId, ObjectDataOptions.contentAndTypeTrue())
        val content = objectData.content as MoveObject
        val fields = content.fields as MoveStructMap
        val values = fields.values
        val paused = values["has_paused"]!!.value as Boolean
        val fee = values["is_open_protocol_fee"]!!.value as Boolean
        val idMap = values["id"]!!.value as Map<*, *>
        val id = idMap["id"] as String
        return Global(id, paused, fee)
    }

    /**
     * Get pool ID for a given token pair
     * @param typeX First token type
     * @param typeY Second token type
     * @returns String Pool ID if found
     */
    fun getPoolId(typeX: String, typeY: String): String {
        val lpName = PackageUtil.getLpName(typeX, typeY)
        val data = GetDynamicFieldObject()
        data.parentObjectId = this.ammConfig.registeredPoolsId
        data.name = DynamicFieldName("0x1::string::String", lpName)
        val request = suiClient.getDynamicFieldObject(data)
        val response = try {
            request.send()
        } catch (e: IOException) {
            throw AmmException(e.message ?: "")
        }
        val result = response.result
        val content = result.data.content as MoveObject
        val fields = content.fields as MoveStructMap
        val value = fields.values["value"]!!
        return value.value.toString()
    }

    /**
     * cache shared object
     * @param objectId
     * @param mutable
     * @return
     */
    private fun getSharedObject(objectId: String, mutable: Boolean): CallArgObjectArg {
        if (objectId.isEmpty()) {
            throw PythException("objectId is null or empty!")
        }
        var objectArg = AMM_SHARED[objectId]
        if (objectArg != null) {
            return objectArg
        }

        val sharedObject = TransactionBuilder.buildSharedObject(suiClient, objectId, mutable)
        AMM_SHARED[objectId] = sharedObject
        return sharedObject
    }

    companion object {
        private const val MODULE = "router"
        private val AMM_SHARED = ConcurrentHashMap<String, CallArgObjectArg>()
    }
}

