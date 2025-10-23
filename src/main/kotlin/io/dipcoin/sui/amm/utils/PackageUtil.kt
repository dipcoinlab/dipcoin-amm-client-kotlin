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

import io.dipcoin.sui.amm.exception.AmmException
import io.dipcoin.sui.bcs.BcsSerializer
import java.io.IOException

/**
 * @author : Same
 * @datetime : 2025/10/5 16:56
 * @Description : package util
 */
object PackageUtil {
    private const val LESS_THAN = -1
    private const val EQUAL = 0
    private const val GREATER_THAN = 1
    private const val ADDR_PREFIX = "0x"

    /**
     * Orders two coin types based on their lexicographical comparison
     * @param typeX First coin type
     * @param typeY Second coin type
     * @returns Tuple of ordered coin types [smaller, larger]
     */
    @JvmStatic
    fun orderType(typeX: String, typeY: String): Array<String> {
        return if (isSortedTypes(typeX, typeY)) {
            arrayOf(typeX, typeY)
        } else {
            arrayOf(typeY, typeX)
        }
    }

    /**
     * Generates LP token name based on coin types
     * This method generates a name for LP tokens by ordering the coin types lexicographically
     * and removing any '0x' prefixes to ensure consistent naming.
     *
     * @param typeX First coin type
     * @param typeY Second coin type
     * @returns LP token name in format `LP-${coinType1}-${coinType2}`
     *
     * @example
     * getLpName(
     *   "0x456::coin::USDC",
     *   "0x789::coin::WSOL"
     * )
     * // Returns: "LP-456::coin::USDC-789::coin::WSOL"
     */
    @JvmStatic
    fun getLpName(typeX: String, typeY: String): String {
        // Sort coin types for consistent ordering
        val orderType = orderType(typeX, typeY)
        // Remove 0x prefix if present
        val sortedTypeX = orderType[0]
        val sortedTypeY = orderType[1]
        val normalizedTypeX = if (sortedTypeX.startsWith(ADDR_PREFIX)) {
            sortedTypeX.substring(2)
        } else {
            sortedTypeX
        }
        val normalizedTypeY = if (sortedTypeY.startsWith(ADDR_PREFIX)) {
            sortedTypeY.substring(2)
        } else {
            sortedTypeY
        }

        // Construct LP token name
        return "LP-$normalizedTypeX-$normalizedTypeY"
    }

    /**
     * Generates LP token type string based on coin types
     * This method generates a complete type identifier for LP tokens. It orders the coin types
     * based on their BCS serialized byte array comparison to ensure consistent LP type identifiers.
     *
     * @param packageId Contract ID
     * @param typeX First coin type
     * @param typeY Second coin type
     * @returns Tuple containing [sortedTypeX, sortedTypeY, lpType] where lpType follows format:
     *          `${packageId}::manage::LP<${coinType1}, ${coinType2}>`
     *
     * @example
     * getLPType(
     *   "0x123",
     *   "0x456::coin::USDC",
     *   "0x789::coin::BTC"
     * )
     * Returns: ["0x456::coin::USDC", "0x789::coin::BTC", "0x123::manage::LP<0x456::coin::USDC, 0x789::coin::BTC>"]
     */
    @JvmStatic
    fun getLpType(packageId: String, typeX: String, typeY: String): Array<String> {
        // Sort coin types to ensure consistent ordering
        val orderType = orderType(typeX, typeY)
        val coinType1 = orderType[0]
        val coinType2 = orderType[1]
        val lpType = "$packageId::manage::LP<$coinType1, $coinType2>"
        return arrayOf(coinType1, coinType2, lpType)
    }

    /**
     * Check if two token types are in sorted order using BCS serialization
     * @param typeX First token type
     * @param typeY Second token type
     * @throws if token types are the same
     * @returns true if typeX < typeY, false otherwise
     */
    @JvmStatic
    fun isSortedTypes(typeX: String, typeY: String): Boolean {
        if (typeX == typeY) {
            throw AmmException("Type X and Type Y cannot be the same")
        }

        // BCS serialize both type names
        val serializedX = serializeTypeName(typeX)
        val serializedY = serializeTypeName(typeY)

        // Compare serialized bytes
        return compareByteArrays(serializedX, serializedY) == LESS_THAN
    }

    /**
     * BCS serialize Move type name for comparison
     * @param typeName Full type name
     * @returns Serialized bytes
     */
    private fun serializeTypeName(typeName: String): ByteArray {
        // Convert string to byte array
        val rawBytes = typeName.toByteArray(Charsets.UTF_8)

        // Serialize byte array
        val ser = BcsSerializer()
        try {
            ser.writeVector<Byte>(rawBytes)
        } catch (e: IOException) {
            throw RuntimeException(e)
        }
        return ser.toByteArray()
    }

    /**
     * Compare two serialized byte arrays
     * @param bytesX First byte array
     * @param bytesY Second byte array
     * @returns Comparison result (EQUAL, LESS_THAN or GREATER_THAN)
     */
    private fun compareByteArrays(bytesX: ByteArray, bytesY: ByteArray): Int {
        val minLen = minOf(bytesX.size, bytesY.size)

        // Compare byte by byte
        for (i in 0 until minLen) {
            val a = bytesX[i].toInt() and 0xFF
            val b = bytesY[i].toInt() and 0xFF
            if (a < b) return LESS_THAN
            if (a > b) return GREATER_THAN
        }

        // If all bytes up to minLen are equal, shorter array comes first
        return when {
            bytesX.size < bytesY.size -> LESS_THAN
            bytesX.size > bytesY.size -> GREATER_THAN
            else -> EQUAL
        }
    }
}

