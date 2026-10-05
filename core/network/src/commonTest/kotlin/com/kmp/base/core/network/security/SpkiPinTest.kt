package com.kmp.base.core.network.security

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

/**
 * Fixtures were generated with openssl: `bare` is the PKCS#1 key (RSA) or uncompressed point (EC)
 * — what Apple's SecKeyCopyExternalRepresentation returns — and `spki` is
 * `openssl pkey -pubout -outform DER`, the bytes OkHttp and every pin recipe hash.
 */
class SpkiPinTest {
    private fun hex(s: String): ByteArray = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private val rsa2048Bare = hex(
        "3082010a0282010100be54355a1d62792d6e7ef04aaf87d29fc24da4a7c421c80ff4319feb2b87bd1a23846743a16cf04790" +
            "89776483e20a03fa400356f5de03a5896252dc61052592191304804ec81ffd5eb9b4fa28d34a5d27f7dccb441259aa0d00fa" +
            "615d90a4907f272a0e81ecaa22d9f04ea9161bc828f19b2beb375d0fcccfbf1c9f0cbcb98f5e75e6fbb2a53c6420f7d1be00" +
            "bd32b582e8e5d91694aeba6a6ff95f241f3bd4e66f13c2deaa3d5c169ac69fc5feab2c37882a6e32092cbe0310529a165c28" +
            "f2ae3d984c8b2bc2d0efba116cf7d76c505e8b7be416d214b3146b66e54cd0a7afd809fc5e6d29785ecaac49c2f9f826bbb8" +
            "1a4a8715bcad372d7e956c8f2b0f530203010001"
    )
    private val rsa2048Spki = hex(
        "30820122300d06092a864886f70d01010105000382010f003082010a0282010100be54355a1d62792d6e7ef04aaf87d29fc2" +
            "4da4a7c421c80ff4319feb2b87bd1a23846743a16cf0479089776483e20a03fa400356f5de03a5896252dc61052592191304" +
            "804ec81ffd5eb9b4fa28d34a5d27f7dccb441259aa0d00fa615d90a4907f272a0e81ecaa22d9f04ea9161bc828f19b2beb37" +
            "5d0fcccfbf1c9f0cbcb98f5e75e6fbb2a53c6420f7d1be00bd32b582e8e5d91694aeba6a6ff95f241f3bd4e66f13c2deaa3d" +
            "5c169ac69fc5feab2c37882a6e32092cbe0310529a165c28f2ae3d984c8b2bc2d0efba116cf7d76c505e8b7be416d214b314" +
            "6b66e54cd0a7afd809fc5e6d29785ecaac49c2f9f826bbb81a4a8715bcad372d7e956c8f2b0f530203010001"
    )

    @Test
    fun `RSA 2048 key is wrapped into the openssl SPKI`() {
        assertContentEquals(rsa2048Spki, SpkiPin.spkiOf(rsa2048Bare))
    }

    private val rsa3072Bare = hex(
        "3082018a0282018100e5acb96837c851da058e174f6c10534fc6701d1b0052ed276cad925a3c7437e54070c5318a55481b13" +
            "a58b94a6081d2e572b9e169090de829c2ab5aa4426b2e3927db75665907dd7b09b7780be2424310dc894604ef5425770c942" +
            "9a9482a5de1d5fadedb6f6c4c5418f30e3854be2f3223362dd7f7611a7a1260e50f6d94413739674e4e7d3639957ae4634a6" +
            "9f722eccca56b5d565b0d06b8cea0320c53cef45120676976dde185dc1b0eb69d86d0962f43b34172644f204752dd75b1d31" +
            "70c1cb9493a2e4f938b694965a2099b29a1c03f90fe864098b6677a75f0e3141aade1f7867df4f8e97bc751a3a1ffe41b341" +
            "b375c55334acfb6732dc6274b38125a197eb6af54c1630a4b91385cafce53265300efe7193e573f7fce335533885c472abb4" +
            "489f566342d541d9be820fb8b099b8cbb766bff83b41bfdb36a0ad7e237c67d16667c694f742767cfcb30b3162942b767bd6" +
            "de08a1893b12fb139452cdde32bac4b2adf4d775d7a8e51c34bebf92d59211e288385fc93021a6a5996ecb0203010001"
    )
    private val rsa3072Spki = hex(
        "308201a2300d06092a864886f70d01010105000382018f003082018a0282018100e5acb96837c851da058e174f6c10534fc6" +
            "701d1b0052ed276cad925a3c7437e54070c5318a55481b13a58b94a6081d2e572b9e169090de829c2ab5aa4426b2e3927db7" +
            "5665907dd7b09b7780be2424310dc894604ef5425770c9429a9482a5de1d5fadedb6f6c4c5418f30e3854be2f3223362dd7f" +
            "7611a7a1260e50f6d94413739674e4e7d3639957ae4634a69f722eccca56b5d565b0d06b8cea0320c53cef45120676976dde" +
            "185dc1b0eb69d86d0962f43b34172644f204752dd75b1d3170c1cb9493a2e4f938b694965a2099b29a1c03f90fe864098b66" +
            "77a75f0e3141aade1f7867df4f8e97bc751a3a1ffe41b341b375c55334acfb6732dc6274b38125a197eb6af54c1630a4b913" +
            "85cafce53265300efe7193e573f7fce335533885c472abb4489f566342d541d9be820fb8b099b8cbb766bff83b41bfdb36a0" +
            "ad7e237c67d16667c694f742767cfcb30b3162942b767bd6de08a1893b12fb139452cdde32bac4b2adf4d775d7a8e51c34be" +
            "bf92d59211e288385fc93021a6a5996ecb0203010001"
    )

    @Test
    fun `RSA 3072 key is wrapped into the openssl SPKI`() {
        assertContentEquals(rsa3072Spki, SpkiPin.spkiOf(rsa3072Bare))
    }

    private val rsa4096Bare = hex(
        "3082020a028202010081ee85bc012d2df3493b11bf60bd1e9f89bf162901a1afbc71d998eea5e9b46c27b82c57dcf03ad820" +
            "116735823ec7c95db920d638ee3a50d2b43312d095e1f70539ca3f1f225890b710c4b244c9cabb048cf00925f968bfe3d33e" +
            "889cfe5c2ce7890b5c4e79327ed866dad141376386349d57c93bea3cac6e62d23d3208ca6b2621e93266c98a51253f99320d" +
            "21036262bbee74ba505048dc5c9b25df9b1851203251dd89ae0e50d705bf817b1ed3d446778c1a67be4e8e1f833fc257fd62" +
            "a4cc1de7191cb34245b7c01903353de2c34b7105b3a75dfa044728676ee4ba66a8b6921f2f841f6b6ad6d385a2f194d9bbba" +
            "c60907f3ed3a056067285c3b72fd3a2e17987541ec446f3494fb131d762dcb39f1e3478aac69f5ab16464860a2ddf7decb7c" +
            "ebea8a27e6178de3bd3762ef55a80da20270d320dd90c3ed1f1ee4383629b0bdb7259b92edc56578a982cfec7bf7f8c71ca4" +
            "74b94d07372257ade3dea40e44389de28401ebb4283d2f606475f2fbe38ded00a5e2fad7d73c7cd7ca5aac758de10047da3f" +
            "400d3023b0eae5f330efeab5dd5e641259fff65f9de0d314aa60ac40206dda2489b2b6da394f06966e86a779dcc46458c694" +
            "ad495f4e103ce285968c610513f8a050cb6e15afdc27381dad9422006c0174e48eaffd7811bffd708a37634f534d5bd98a7e" +
            "258dee21aaf665f0ef52d5593263d385c5ed7428590203010001"
    )
    private val rsa4096Spki = hex(
        "30820222300d06092a864886f70d01010105000382020f003082020a028202010081ee85bc012d2df3493b11bf60bd1e9f89" +
            "bf162901a1afbc71d998eea5e9b46c27b82c57dcf03ad820116735823ec7c95db920d638ee3a50d2b43312d095e1f70539ca" +
            "3f1f225890b710c4b244c9cabb048cf00925f968bfe3d33e889cfe5c2ce7890b5c4e79327ed866dad141376386349d57c93b" +
            "ea3cac6e62d23d3208ca6b2621e93266c98a51253f99320d21036262bbee74ba505048dc5c9b25df9b1851203251dd89ae0e" +
            "50d705bf817b1ed3d446778c1a67be4e8e1f833fc257fd62a4cc1de7191cb34245b7c01903353de2c34b7105b3a75dfa0447" +
            "28676ee4ba66a8b6921f2f841f6b6ad6d385a2f194d9bbbac60907f3ed3a056067285c3b72fd3a2e17987541ec446f3494fb" +
            "131d762dcb39f1e3478aac69f5ab16464860a2ddf7decb7cebea8a27e6178de3bd3762ef55a80da20270d320dd90c3ed1f1e" +
            "e4383629b0bdb7259b92edc56578a982cfec7bf7f8c71ca474b94d07372257ade3dea40e44389de28401ebb4283d2f606475" +
            "f2fbe38ded00a5e2fad7d73c7cd7ca5aac758de10047da3f400d3023b0eae5f330efeab5dd5e641259fff65f9de0d314aa60" +
            "ac40206dda2489b2b6da394f06966e86a779dcc46458c694ad495f4e103ce285968c610513f8a050cb6e15afdc27381dad94" +
            "22006c0174e48eaffd7811bffd708a37634f534d5bd98a7e258dee21aaf665f0ef52d5593263d385c5ed7428590203010001"
    )

    @Test
    fun `RSA 4096 key is wrapped into the openssl SPKI`() {
        assertContentEquals(rsa4096Spki, SpkiPin.spkiOf(rsa4096Bare))
    }

    private val p256Bare = hex(
        "04e9a5cf085e2666ce32d6a6e64fff8655f341f8f6c649179f2e1407cd107f4d6cba2b32b81abf276a7b8767fd43f15560ce" +
            "add6df563c52fb9d65de1fad964c5e"
    )
    private val p256Spki = hex(
        "3059301306072a8648ce3d020106082a8648ce3d03010703420004e9a5cf085e2666ce32d6a6e64fff8655f341f8f6c64917" +
            "9f2e1407cd107f4d6cba2b32b81abf276a7b8767fd43f15560ceadd6df563c52fb9d65de1fad964c5e"
    )

    @Test
    fun `EC P-256 key is wrapped into the openssl SPKI`() {
        assertContentEquals(p256Spki, SpkiPin.spkiOf(p256Bare))
    }

    private val p384Bare = hex(
        "04120c5411eb1a6fd27dc91b1679ff9bcfac2e38d4ee89ac7aa9c0acc8580b273ab9e60028473415ec175888d8d886ba9ad5" +
            "10c74df4c527b0a16b00345575b1d1a267283ef0850f6e77252bf9283de47b128d502b24e845df9abdc1c229e499d4"
    )
    private val p384Spki = hex(
        "3076301006072a8648ce3d020106052b8104002203620004120c5411eb1a6fd27dc91b1679ff9bcfac2e38d4ee89ac7aa9c0" +
            "acc8580b273ab9e60028473415ec175888d8d886ba9ad510c74df4c527b0a16b00345575b1d1a267283ef0850f6e77252bf9" +
            "283de47b128d502b24e845df9abdc1c229e499d4"
    )

    @Test
    fun `EC P-384 key is wrapped into the openssl SPKI`() {
        assertContentEquals(p384Spki, SpkiPin.spkiOf(p384Bare))
    }

    @Test
    fun `unknown key size is rejected rather than hashed unwrapped`() {
        assertNull(SpkiPin.spkiOf(ByteArray(10)))
    }
}
