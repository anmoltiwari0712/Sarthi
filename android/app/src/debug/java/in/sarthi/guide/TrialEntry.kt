package `in`.sarthi.guide

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun TrialEntry(language: String) {
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    Spacer(Modifier.height(12.dp))
    OutlinedButton(
        onClick = { activity.startActivity(Intent(activity, TrialActivity::class.java).putExtra("language", language)) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) { Text(context.getString(R.string.trial_open)) }
}
