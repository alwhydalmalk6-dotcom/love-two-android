package com.lovetwo.chat

import android.content.Context
import android.provider.ContactsContract

data class ContactItem(
    val name: String,
    val phoneNumber: String
)

class ContactsManager(context: Context) {

    private val resolver = context.contentResolver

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
                val key = number.filter { it.isDigit() }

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
