package github.regularrabbit05.gpsemu

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) +
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()

        val launcher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (it.values.all { b -> b }) ContextCompat.startForegroundService(this, Intent(this, TcpServerService::class.java))
        }

        if (p.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            ContextCompat.startForegroundService(this, Intent(this, TcpServerService::class.java))
        } else {
            launcher.launch(p)
        }

        setContent {
            Box(Modifier.fillMaxSize(), Alignment.Center) { Text("App is running in the background") }
        }
    }
}
