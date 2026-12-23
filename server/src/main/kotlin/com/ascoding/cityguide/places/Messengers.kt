package com.ascoding.cityguide.places

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber

private val phones = PhoneNumberUtil.getInstance()
private val whatsappLink = Regex("""(?:wa\.me/|whatsapp\.com/send/?\?(?:.*&)?phone=)(?:\+|%2B)?(\d+)""", RegexOption.IGNORE_CASE)
private val telegramLink = Regex("""^(?:(?:https?://)?(?:t|telegram)\.me/|@)?([a-z]\w{4,31})/?(?:\?.*)?$""", RegexOption.IGNORE_CASE)

/** Служебные адреса t.me, а не аккаунты. */
private val telegramPages = setOf("joinchat", "share", "addstickers", "proxy")

/** Номер WhatsApp одними цифрами из ссылки или телефона; null, если это не международный номер. */
internal fun whatsappNumber(value: String): String? {
    val digits = whatsappLink.find(value)?.groupValues?.get(1)
        ?: value.takeIf { it.none(Char::isLetter) }?.filter(Char::isDigit)
        ?: return null
    return parse("+$digits")?.let(::digits)
}

/** Имя аккаунта Telegram без @. */
internal fun telegramAccount(value: String): String? =
    telegramLink.matchEntire(value.trim())?.groupValues?.get(1)?.takeIf { it.lowercase() !in telegramPages }

/**
 * Первый мобильный номер: на городской в мессенджер не написать.
 * Зарегистрирован ли он в WhatsApp, узнать нельзя — об этом скажет само приложение.
 */
internal fun mobileNumber(phone: String): String? =
    phone.split(',', ';', '/').firstNotNullOfOrNull { part ->
        parse(part.trim())
            // В США и Канаде мобильные номера не отличаются от городских
            ?.takeIf { phones.getNumberType(it) in setOf(PhoneNumberType.MOBILE, PhoneNumberType.FIXED_LINE_OR_MOBILE) }
            ?.let(::digits)
    }

private fun digits(number: PhoneNumber) =
    phones.format(number, PhoneNumberUtil.PhoneNumberFormat.E164).removePrefix("+")

/** Без кода страны номер не разобрать: тогда null. */
private fun parse(phone: String) = try {
    phones.parse(phone, null).takeIf(phones::isValidNumber)
} catch (_: NumberParseException) {
    null
}
