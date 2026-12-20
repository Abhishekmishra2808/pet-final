package studio.manjupets.auth.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.auth.SessionViewModel

@Composable
fun AdminInvitePanel(viewModel: SessionViewModel) {
    var email by remember { mutableStateOf("") }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    Text("Invite a staff member by email. This writes a Firestore invite. It does not create the staff password.")
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(email, { email = it }, label = { Text("Staff email") }, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    Button(onClick = { viewModel.inviteStaff(email) }, enabled = !busy) { Text("Save staff invite") }
    if (message != null) {
        Spacer(Modifier.height(8.dp))
        Text(message.orEmpty())
    }
}
