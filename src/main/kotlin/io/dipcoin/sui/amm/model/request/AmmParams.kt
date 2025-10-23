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

package io.dipcoin.sui.amm.model.request

import io.dipcoin.sui.amm.constant.SwapConstant
import java.math.BigInteger

/**
 * @author : Same
 * @datetime : 2025/10/5 11:20
 * @Description : Parameters for adding liquidity to a pool
 */
data class AddLiquidityParams(
    /** Pool ID to add liquidity to (e.g. 0x1234...abcdef) */
    val poolId: String,

    /** Token X type in package::module::struct format (e.g. 0xdba...::usdc::USDC) */
    val typeX: String,

    /** Token Y type in package::module::struct format (e.g. 0xdba...::wsol::WSOL) */
    val typeY: String,

    /** Amount of token X to add */
    var amountX: BigInteger? = null,

    /** Amount of token Y to add */
    var amountY: BigInteger? = null,

    /** Slippage tolerance, defaults to 0.05 (5%) if not specified */
    var slippage: BigInteger = SwapConstant.DEFAULT_SLIPPAGE
)

/**
 * @author : Same
 * @datetime : 2025/10/15 17:22
 * @Description : Parameters for removing liquidity from a pool
 */
data class RemoveLiquidityParams(
    /** Pool ID to remove liquidity from */
    val poolId: String,

    /** Token X type in package::module::struct format */
    val typeX: String,

    /** Token Y type in package::module::struct format */
    val typeY: String,

    /** Amount of LP tokens (Coin<LP<X,Y>> type) to remove */
    var removeLpAmount: BigInteger? = null,

    /** Slippage tolerance, defaults to 0.05 (5%) if not specified */
    var slippage: BigInteger? = null
)

/**
 * @author : Same
 * @datetime : 2025/10/6 15:03
 * @Description : Parameters for swap operations
 */
data class SwapParams(
    /** Pool ID to perform swap in */
    val poolId: String,

    /** Token X type in package::module::struct format */
    val typeX: String,

    /** Token Y type in package::module::struct format */
    val typeY: String,

    /** Input token amount for exact input swaps */
    var amountIn: BigInteger? = null,

    /** Output token amount for exact output swaps */
    var amountOut: BigInteger? = null,

    /** Slippage tolerance, defaults to 0.05 (5%) if not specified */
    var slippage: BigInteger = SwapConstant.DEFAULT_SLIPPAGE
)

