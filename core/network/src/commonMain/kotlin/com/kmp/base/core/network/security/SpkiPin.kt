package com.kmp.base.core.network.security

/**
 * Builds standard `sha256/<base64>` SPKI pins from raw public-key bytes.
 *
 * OkHttp's `CertificatePinner` (Android) and every `openssl ... | sha256` recipe hash the full
 * DER `SubjectPublicKeyInfo`. Apple's `SecKeyCopyExternalRepresentation` returns only the bare
 * key (PKCS#1 for RSA, an uncompressed X9.63 point for EC), so hashing it directly yields a
 * value that can never equal the Android pin. Prepending the fixed SPKI header for the key type
 * makes one pin value valid on both platforms.
 */
// The numbers are fixed ASN.1/key-size constants; naming each one would obscure the table.
@Suppress("MagicNumber")
internal object SpkiPin {
    private fun hex(s: String): ByteArray = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // AlgorithmIdentifier + BIT STRING prefix for each supported key type, keyed by the length of
    // the bare key as returned by SecKeyCopyExternalRepresentation.
    private val headersByKeyLength: Map<Int, ByteArray> =
        mapOf(
            // RSA 2048 (PKCS#1 RSAPublicKey, 270 bytes)
            270 to hex("30820122300d06092a864886f70d01010105000382010f00"),
            // RSA 3072 (PKCS#1, 398 bytes)
            398 to hex("308201a2300d06092a864886f70d01010105000382018f00"),
            // RSA 4096 (PKCS#1, 526 bytes)
            526 to hex("30820222300d06092a864886f70d01010105000382020f00"),
            // EC P-256 (uncompressed point, 65 bytes)
            65 to hex("3059301306072a8648ce3d020106082a8648ce3d030107034200"),
            // EC P-384 (uncompressed point, 97 bytes)
            97 to hex("3076301006072a8648ce3d020106052b81040022036200")
        )

    /** The DER SPKI for [bareKey], or null if the key type/size is not one we know how to wrap. */
    fun spkiOf(bareKey: ByteArray): ByteArray? = headersByKeyLength[bareKey.size]?.let { it + bareKey }
}
