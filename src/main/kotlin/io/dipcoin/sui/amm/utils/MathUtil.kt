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

package io.dipcoin.sui.amm.utils

import io.dipcoin.sui.amm.constant.SwapConstant
import io.dipcoin.sui.amm.exception.AmmException
import java.math.BigInteger

/**
 * @author : Same
 * @datetime : 2025/10/6 15:24
 * @Description : Utility class for performing swap-related mathematical calculations
 */
object MathUtil {
    private val MAX_FEE_RATE = BigInteger("2000") // Maximum transaction fee rate 20%
    private val FEE_SCALE = BigInteger("10000")
    private val U64_MAX = BigInteger("18446744073709551615")
    private val THOUSAND = BigInteger("1000")

    /**
     * Calculate output amount for a swap given input amount and reserves
     * @param feeRate Fee rate to apply to swap
     * @param amountIn Input token amount
     * @param reserveIn Reserve of input token
     * @param reserveOut Reserve of output token
     * @returns Expected output amount after fees
     */
    @JvmStatic
    fun getAmountOut(feeRate: BigInteger, amountIn: BigInteger, reserveIn: BigInteger, reserveOut: BigInteger): BigInteger {
        // Special case: if fee_rate = 0, amount_out = y*amount_in/(x + amount_in)
        validateFeeRate(feeRate)
        if (amountIn <= BigInteger.ZERO) {
            throw AmmException("Zero amount")
        }
        if (reserveIn <= BigInteger.ZERO || reserveOut <= BigInteger.ZERO) {
            throw AmmException("Reserves empty")
        }

        // Calculate output required considering fees
        val feeMultiplier = FEE_SCALE - feeRate
        val coinInValAfterFees = amountIn * feeMultiplier
        val newReserveIn = reserveIn * FEE_SCALE + coinInValAfterFees

        // Check if the denominator is zero
        validateZero(newReserveIn)

        val numerator = coinInValAfterFees * reserveOut
        val amountOut = numerator / newReserveIn

        if (amountOut >= U64_MAX) {
            throw AmmException("U64 overflow")
        }
        return amountOut
    }

    /**
     * Calculate required input amount for desired output amount
     * @param feeRate Fee rate to apply to swap
     * @param amountOut Desired output token amount
     * @param reserveIn Reserve of input token
     * @param reserveOut Reserve of output token
     * @returns Required input amount including fees
     */
    @JvmStatic
    fun getAmountIn(feeRate: BigInteger, amountOut: BigInteger, reserveIn: BigInteger, reserveOut: BigInteger): BigInteger {
        validateFeeRate(feeRate)
        if (amountOut <= BigInteger.ZERO) {
            throw AmmException("Zero amount")
        }
        if (reserveIn <= BigInteger.ZERO || reserveOut <= BigInteger.ZERO) {
            throw AmmException("Reserves empty")
        }

        // Calculate input required considering fees
        val feeMultiplier = FEE_SCALE - feeRate
        val numerator = reserveIn * amountOut * FEE_SCALE
        val denominator = (reserveOut - amountOut) * feeMultiplier

        // Check if the denominator is zero
        validateZero(denominator)

        val amountIn = numerator / denominator + BigInteger.ONE
        if (amountIn >= U64_MAX) {
            throw AmmException("U64 overflow")
        }
        return amountIn
    }

    /**
     *
     * @param coinXDesired
     * @param coinYDesired
     * @param coinXReserve
     * @param coinYReserve
     * @return
     */
    @JvmStatic
    fun calcOptimalCoinValues(
        coinXDesired: BigInteger,
        coinYDesired: BigInteger,
        coinXReserve: BigInteger,
        coinYReserve: BigInteger
    ): Array<BigInteger> {
        if (coinXReserve == BigInteger.ZERO && coinYReserve == BigInteger.ZERO) {
            return arrayOf(coinXDesired, coinYDesired)
        }

        val coinYReturned = mulDiv(coinXDesired, coinYDesired, coinXReserve)
        if (coinYReturned <= coinYDesired) {
            return arrayOf(coinXDesired, coinYReturned)
        } else {
            val coinXReturned = mulDiv(coinYDesired, coinXDesired, coinYReserve)
            if (coinXReturned >= coinXDesired) {
                throw AmmException("Over limit")
            }
            return arrayOf(coinXReturned, coinYDesired)
        }
    }

    /**
     * Calculate LP token amount to mint for provided liquidity
     * @param optimalCoinX Optimal amount of token X being added
     * @param optimalCoinY Optimal amount of token Y being added
     * @param coinXReserve Current reserve of token X in pool
     * @param coinYReserve Current reserve of token Y in pool
     * @param lpSupply Current total supply of LP tokens
     * @returns Amount of LP tokens to mint
     */
    @JvmStatic
    fun getExpectedLiquidityAmount(
        optimalCoinX: BigInteger,
        optimalCoinY: BigInteger,
        coinXReserve: BigInteger,
        coinYReserve: BigInteger,
        lpSupply: BigInteger
    ): BigInteger {
        // First time adding liquidity - use geometric mean
        if (coinXReserve == BigInteger.ZERO && coinYReserve == BigInteger.ZERO && lpSupply == BigInteger.ZERO) {
            val liquidityAmount = (optimalCoinX * optimalCoinY).sqrt() - THOUSAND

            validateOverflow(liquidityAmount)
            return liquidityAmount
        }

        // Calculate proportional LP tokens based on contribution ratio
        val xLiq = lpSupply * optimalCoinX / coinXReserve
        val yLiq = lpSupply * optimalCoinY / coinYReserve

        // Return the smaller value to maintain ratio
        return if (xLiq < yLiq) {
            validateOverflow(xLiq)
            xLiq
        } else {
            validateOverflow(yLiq)
            yLiq
        }
    }

    /**
     * Performs multiplication then division: (x * y) / z
     * @param x First number to multiply
     * @param y Second number to multiply
     * @param z Number to divide by
     * @returns Result of (x * y) / z
     * @throws AmmException division by zero or U64 overflow
     */
    @JvmStatic
    fun mulDiv(x: BigInteger, y: BigInteger, z: BigInteger): BigInteger {
        validateZero(z)
        val result = x * y / z
        validateOverflow(result)
        return result
    }

    /**
     * get the calculated amount after applying slippage
     * @param amount
     * @param slippage
     * @returns Result of( amount * (10000 - slippage) / 10000)
     * @throws AmmException division by zero or U64 overflow
     */
    @JvmStatic
    fun getSlippageAmount(amount: BigInteger, slippage: BigInteger): BigInteger {
        return amount * (SwapConstant.SLIPPAGE_SCALE - slippage) / SwapConstant.SLIPPAGE_SCALE
    }

    /**
     * validate fee rate
     * @param amount
     */
    @JvmStatic
    fun validateFeeRate(amount: BigInteger) {
        if (amount >= MAX_FEE_RATE || amount < BigInteger.ZERO) {
            throw AmmException("Invalid fee rate")
        }
    }

    /**
     * validate overflow amount
     * @param amount
     */
    @JvmStatic
    fun validateOverflow(amount: BigInteger) {
        if (amount > U64_MAX) {
            throw AmmException("U64 overflow")
        }
    }

    /**
     * validate zero amount
     * @param amount
     */
    @JvmStatic
    fun validateZero(amount: BigInteger?) {
        if (amount == null || amount == BigInteger.ZERO) {
            throw AmmException("Division by zero")
        }
    }

    /**
     * validate amount
     * @param amount
     */
    @JvmStatic
    fun validateAmount(amount: BigInteger?) {
        if (amount == null || amount <= BigInteger.ZERO) {
            throw AmmException("Amount must be greater than 0")
        }
    }

    /**
     * validate slippage
     * @param slippage
     */
    @JvmStatic
    fun validateSlippage(slippage: BigInteger?) {
        if (slippage == null || slippage >= SwapConstant.SLIPPAGE_SCALE) {
            throw AmmException("Slippage must be less than 100%")
        }
    }
}

