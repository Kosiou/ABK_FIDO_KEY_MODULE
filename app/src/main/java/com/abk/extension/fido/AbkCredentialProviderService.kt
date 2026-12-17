package com.abk.extension.fido

import android.app.PendingIntent
import android.content.Intent
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import kotlin.concurrent.thread
import org.json.JSONObject
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.CreateCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.provider.BeginCreateCredentialRequest
import androidx.credentials.provider.BeginCreateCredentialResponse
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CreateEntry
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import androidx.credentials.provider.PublicKeyCredentialEntry

class AbkCredentialProviderService : CredentialProviderService() {
    override fun onBeginGetCredentialRequest(
        request: BeginGetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException>,
    ) {
        // Reading metadata via libsu must not block the provider main thread.
        thread(name = "abk-passkeys") {
            val result = runCatching {
                val records = FidoStoreManager.read()?.credentials().orEmpty()
                val entries = request.beginGetCredentialOptions
                    .filterIsInstance<BeginGetPublicKeyCredentialOption>()
                    .flatMap { option ->
                        val filter = runCatching { PasskeyFilter.parse(JSONObject(option.requestJson)) }
                            .getOrNull() ?: return@flatMap emptyList()
                        records.filter(filter::matches).map { record ->
                            val label = record.userName.ifBlank { record.accountLabel(this) }
                            PublicKeyCredentialEntry(
                                context = this,
                                username = label,
                                displayName = record.accountLabel(this) + " · #" + (record.slot + 1),
                                pendingIntent = activityIntent(1000, record),
                                beginGetPublicKeyCredentialOption = option,
                            )
                        }
                    }
                BeginGetCredentialResponse.Builder().setCredentialEntries(entries).build()
            }
            if (!cancellationSignal.isCanceled) result.fold(
                onSuccess = { callback.onResult(it) },
                onFailure = { callback.onError(GetCredentialUnknownException(getString(R.string.provider_get_failed))) },
            )
        }
    }

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>,
    ) {
        if (request.type != PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL) {
            callback.onError(CreateCredentialUnknownException(getString(R.string.provider_type_unsupported)))
            return
        }
        callback.onResult(
            BeginCreateCredentialResponse.Builder().addCreateEntry(
                CreateEntry(
                    accountName = getString(R.string.app_name),
                    pendingIntent = activityIntent(2000),
                    description = getString(R.string.provider_entry_description),
                )
            ).build()
        )
    }

    override fun onClearCredentialStateRequest(
        request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<Void?, ClearCredentialException>,
    ) = callback.onResult(null)

    private fun activityIntent(requestCode: Int, record: FidoCredentialRecord? = null): PendingIntent {
        val target = Intent(this, CredentialProviderActivity::class.java)
        if (record != null) {
            // Extras alone do not differentiate PendingIntents. Never key by a reusable slot.
            target.identifier = java.util.UUID.randomUUID().toString()
            target.putExtra(EXTRA_ID, record.credId)
            target.putExtra(EXTRA_RP, record.rpId)
        }
        return PendingIntent.getActivity(this, requestCode, target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }

    companion object {
        const val EXTRA_ID = "com.abk.extension.fido.credentialId"
        const val EXTRA_RP = "com.abk.extension.fido.rpId"
    }
}
