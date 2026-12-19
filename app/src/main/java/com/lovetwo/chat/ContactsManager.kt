package com.lovetwo.chat

import android.content.Context
import android.provider.ContactsContract

data class ContactItem(
    val name: String,
    val phoneNumber: String
)

class ContactsManager(context: Context) {

    private val resolver = context.contentResolver

    private fun normalizeKey(raw: String): String {
        var digits = raw.mapNotNull { it.digitToIntOrNull() }
            .joinToString("")

        if (digits.startsWith("00")) {
            digits = digits.removePrefix("00")
        }

        return when {
            digits.startsWith("967") &&
                digits.length == 12 -> digits.removePrefix("967")

            digits.startsWith("0") &&
                digits.length == 10 -> digits.removePrefix("0")

            digits.startsWith("7") &&
                digits.length == 9 -> digits

            else -> digits
        }
    }

    fun loadContacts(): List<ContactItem> {
        val contacts = LinkedHashMap<String, ContactItem>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->

            val nameIndex = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )

            val numberIndex = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIndex)?.trim().orEmpty()
                val number = cursor.getString(numberIndex)?.trim().orEmpty()
                val key = normalizeKey(number)

                if (name.isNotBlank() && key.isNotBlank()) {
                    contacts.putIfAbsent(
                        key,
                        ContactItem(name, number)
                    )
                }
            }
        }

        return contacts.values.toList()
    }
}
