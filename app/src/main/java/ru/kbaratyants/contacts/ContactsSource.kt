package ru.kbaratyants.contacts

import android.content.ContentResolver
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.database.getStringOrNull

/** One phone entry: a contact with two different numbers is represented by two items. */
data class Contact(val id: Long, val name: String?, val phoneNumber: String?)

fun ContentResolver.fetchContacts(): List<Contact> {
    val projection = arrayOf(
        Phone._ID,
        Phone.CONTACT_ID,
        Phone.DISPLAY_NAME,
        Phone.NUMBER,
        Phone.NORMALIZED_NUMBER,
    )
    val cursor = query(Phone.CONTENT_URI, projection, null, null, Phone.SORT_KEY_PRIMARY)
        ?: return emptyList()
    return cursor.use {
        val id = it.getColumnIndexOrThrow(Phone._ID)
        val contactId = it.getColumnIndexOrThrow(Phone.CONTACT_ID)
        val name = it.getColumnIndexOrThrow(Phone.DISPLAY_NAME)
        val number = it.getColumnIndexOrThrow(Phone.NUMBER)
        val normalizedNumber = it.getColumnIndexOrThrow(Phone.NORMALIZED_NUMBER)
        // Messengers sync their own copy of a contact, so the same number comes once per account.
        val seen = mutableSetOf<Pair<Long, String?>>()
        buildList {
            while (it.moveToNext()) {
                val phoneNumber = it.getStringOrNull(number)
                val uniqueNumber = it.getStringOrNull(normalizedNumber) ?: phoneNumber
                if (seen.add(it.getLong(contactId) to uniqueNumber)) {
                    add(Contact(it.getLong(id), it.getStringOrNull(name), phoneNumber))
                }
            }
        }
    }
}
