package com.ascoding.cityguide.places

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessengersTest {

    @Test
    fun `only mobile numbers with country code are used`() {
        assertEquals("77011234567", mobileNumber("+7 727 334 1156, +7 (701) 123-45-67"))
        assertNull(mobileNumber("+7 727 334 1156")) // городской
        assertNull(mobileNumber("8 701 123 45 67"))
        assertNull(mobileNumber("505"))
    }

    @Test
    fun `whatsapp and telegram are read from links and plain values`() {
        assertEquals("77011234567", whatsappNumber("https://wa.me/77011234567?text=hi"))
        assertEquals("77011234567", whatsappNumber("https://api.whatsapp.com/send?text=a&phone=%2B77011234567"))
        assertEquals("77011234567", whatsappNumber("+7 701 123 45 67"))
        assertNull(whatsappNumber("https://wa.me/message/ABC123"))

        assertEquals("coffee_almaty", telegramAccount("https://t.me/coffee_almaty"))
        assertEquals("coffee_almaty", telegramAccount("@coffee_almaty"))
        assertNull(telegramAccount("https://t.me/joinchat/AAAA"))
        assertNull(telegramAccount("https://t.me/+AbCdEf"))
        assertNull(telegramAccount("https://evil.com/coffee"))
    }
}
