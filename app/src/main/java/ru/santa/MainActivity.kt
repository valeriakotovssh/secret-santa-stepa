package ru.santa

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val vm: SantaViewModel by viewModels()

    private val contactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) vm.contacts = ContactsReader.read(this)
            else vm.error = "Без доступа к контактам можно добавлять участников вручную."
        }

    private val smsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) vm.send() else vm.error = "Без разрешения на SMS приложение не сможет разослать пары."
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val actions = Actions(
            pickContacts = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
            send = { smsPermission.launch(Manifest.permission.SEND_SMS) },
        )
        setContent {
            FlavorTheme {
                BackHandler(enabled = vm.screen != Screen.WELCOME && !vm.sending) { vm.back() }
                FlavorScreens(vm, actions)
                vm.contacts?.let { list ->
                    ContactPickerDialog(
                        contacts = list,
                        onDismiss = { vm.contacts = null },
                        onAdd = { vm.addAll(it); vm.contacts = null },
                    )
                }
                vm.error?.let { ErrorDialog(it) { vm.error = null } }
            }
        }
    }
}
