package org.gachichio.capsule.data

/** builder §6.1: the only copy of these values in the app. Tap-initiated links only; no SDK, no request. */
object Support {
    const val PAYSTACK_URL = "https://paystack.shop/pay/gachichio"
    const val LIGHTNING = "gachichio@walletofsatoshi.com"
    const val BTC_TAPROOT = "bc1ptrd8ykgu046nkwjml4kvtke0vz6ga0cmhccmgkpspwuswrasjspqq6yfu6"
    const val SIGN_OFF_NAME = "Brian Gachichio"
    const val SIGN_OFF_URL = "https://x.com/b_gachichio"
    const val SOURCE_URL = "https://github.com/bgachichio/pixel-capsule"
}

/** BIP-350 bech32m checksum, used by a unit test so a mistyped address can never ship. */
object Bech32m {
    private const val CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    private const val CONST = 0x2bc830a3

    private fun polymod(values: IntArray): Int {
        val gen = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)
        var chk = 1
        for (v in values) {
            val b = chk ushr 25
            chk = ((chk and 0x1ffffff) shl 5) xor v
            for (i in 0 until 5) if ((b ushr i) and 1 == 1) chk = chk xor gen[i]
        }
        return chk
    }

    fun isValid(addr: String): Boolean {
        if (addr != addr.lowercase() && addr != addr.uppercase()) return false
        val s = addr.lowercase()
        val pos = s.lastIndexOf('1')
        if (pos < 1 || pos + 7 > s.length || s.length > 90) return false
        val hrp = s.substring(0, pos)
        val data = s.substring(pos + 1).map { CHARSET.indexOf(it) }
        if (data.any { it < 0 }) return false
        val expanded = hrp.map { it.code ushr 5 } + 0 + hrp.map { it.code and 31 }
        return polymod((expanded + data).toIntArray()) == CONST
    }
}
