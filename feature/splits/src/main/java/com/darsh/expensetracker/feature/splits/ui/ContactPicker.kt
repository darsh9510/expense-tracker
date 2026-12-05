package com.darsh.expensetracker.feature.splits.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.result.contract.ActivityResultContract

/** One number picked from the phone's contacts. */
data class PickedContact(val name: String, val phone: String, val lookupKey: String?)

/**
 * Opens the phone's own contact picker, showing numbers (spec 3.1). The picker lets the app
 * read only the one number you tap, so the app needs no contacts permission.
 */
class PickContactNumber : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent = Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }

    companion object {
        /** Reads the name and number behind the picked [uri], or null if the phone gave nothing back. */
        fun read(context: Context, uri: Uri): PickedContact? = runCatching {
            context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.LOOKUP_KEY), null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                PickedContact(name = c.getString(0).orEmpty(), phone = c.getString(1).orEmpty(), lookupKey = c.getString(2))
            }
        }.getOrNull()
    }
}
