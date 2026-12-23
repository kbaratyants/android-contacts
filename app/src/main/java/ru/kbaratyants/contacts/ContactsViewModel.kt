package ru.kbaratyants.contacts

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ContactsState {
    data object NotRequested : ContactsState
    data object Loading : ContactsState
    data object Failed : ContactsState
    data class Loaded(val contacts: ImmutableList<Contact>) : ContactsState
}

class ContactsViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow<ContactsState>(ContactsState.NotRequested)
    val state: StateFlow<ContactsState> = _state.asStateFlow()

    /** Safe to call repeatedly: the list is read once per ViewModel lifetime. */
    fun loadOnce() {
        if (_state.value != ContactsState.NotRequested) return
        _state.value = ContactsState.Loading
        viewModelScope.launch {
            _state.value = try {
                val contacts = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.fetchContacts()
                }
                ContactsState.Loaded(contacts.toImmutableList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Log.w(TAG, "Permission was revoked while loading", e)
                ContactsState.NotRequested
            } catch (e: RuntimeException) {
                // The provider lives in another process and may be vendor-modified.
                Log.e(TAG, "Contacts provider failed", e)
                ContactsState.Failed
            }
        }
    }

    private companion object {
        const val TAG = "ContactsViewModel"
    }
}
