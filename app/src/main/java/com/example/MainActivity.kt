package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.example.notifications.InviteNotificationHelper
import com.example.ui.FloraCicloApp

class MainActivity : FragmentActivity() {

    private var openInvitesTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(InviteNotificationHelper.EXTRA_OPEN_INVITES, false) == true) {
            openInvitesTrigger++
        }
        setContent {
            FloraCicloApp(openInvitesTrigger = openInvitesTrigger)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(InviteNotificationHelper.EXTRA_OPEN_INVITES, false)) {
            openInvitesTrigger++
        }
    }
}
