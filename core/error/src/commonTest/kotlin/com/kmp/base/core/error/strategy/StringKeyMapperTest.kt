package com.kmp.base.core.error.strategy

import kotlin.test.Test
import kotlin.test.assertEquals

class StringKeyMapperTest {
    @Test
    fun `each mapper changes the key as its name says`() {
        assertEquals("msg.error_server", StringKeyMapper.withPrefix("msg.").map("error_server"))
        assertEquals("error_server_text", StringKeyMapper.withSuffix("_text").map("error_server"))
        assertEquals("server", StringKeyMapper.removePrefix("error_").map("error_server"))
        assertEquals("msg_server", StringKeyMapper.replacePrefix("error_", "msg_").map("error_server"))
    }

    @Test
    fun `a key without the prefix is left alone`() {
        assertEquals("network_error_", StringKeyMapper.replacePrefix("error_", "msg_").map("network_error_"))
        assertEquals("network", StringKeyMapper.removePrefix("error_").map("network"))
    }

    @Test
    fun `chained mappers run in order`() {
        val mapper = StringKeyMapper.chain(
            StringKeyMapper.removePrefix("error_"),
            StringKeyMapper.withPrefix("msg."),
            StringKeyMapper.withSuffix("_text"),
        )
        assertEquals("msg.server_text", mapper.map("error_server"))
    }
}
